package fshmn.kerkesat.server.logjika;

import fshmn.kerkesat.common.modeli.DokumentMePermbajtje;
import fshmn.kerkesat.common.protokolli.KodiPergjigjes;
import fshmn.kerkesat.server.db.KerkesaDao.DokumentIRuajtur;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Ruan skedarët në disk. Shkrimi dhe llogaritja e SHA-256 janë operacione të gjata, prandaj dokumentet e një
 * kërkese përpunohen paralelisht në një thread pool të vetin.
 */
public class DepoDokumenteve implements AutoCloseable {

    private final Path dosja;
    private final ExecutorService punetoret =
            Executors.newFixedThreadPool(4, puna -> new Thread(puna, "dokumentet"));

    public DepoDokumenteve(Path dosja) {
        this.dosja = dosja;
        try {
            Files.createDirectories(dosja);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Kthehet vetëm pasi të jenë shkruar të gjithë skedarët; nëse dështon njëri, fshihen edhe të tjerët. */
    public List<DokumentIRuajtur> ruaj(List<DokumentMePermbajtje> dokumentet) {
        List<Future<DokumentIRuajtur>> punet = new ArrayList<>();
        for (DokumentMePermbajtje dokumenti : dokumentet) {
            punet.add(punetoret.submit(() -> shkruaj(dokumenti)));
        }

        List<DokumentIRuajtur> teRuajturit = new ArrayList<>();
        Exception gabimi = null;
        for (Future<DokumentIRuajtur> puna : punet) {
            try {
                teRuajturit.add(puna.get());
            } catch (ExecutionException e) {
                gabimi = e;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                gabimi = e;
            }
        }
        if (gabimi != null) {
            fshi(teRuajturit);
            throw new IllegalStateException("Dokumentet nuk u ruajtën", gabimi);
        }
        return teRuajturit;
    }

    private DokumentIRuajtur shkruaj(DokumentMePermbajtje dokumenti) throws IOException {
        // Emri në disk gjenerohet nga serveri; emri i përdoruesit nuk bëhet kurrë pjesë e shtegut.
        String emriNeDisk = UUID.randomUUID().toString();
        byte[] permbajtja = dokumenti.permbajtja();
        // SYNC: skedari është vërtet në disk para se databaza ta regjistrojë.
        Files.write(dosja.resolve(emriNeDisk), permbajtja, StandardOpenOption.CREATE_NEW, StandardOpenOption.SYNC);
        return new DokumentIRuajtur(dokumenti.emri(), emriNeDisk, permbajtja.length, sha256(permbajtja));
    }

    public DokumentMePermbajtje lexo(DokumentIRuajtur dokumenti) {
        try {
            byte[] permbajtja = Files.readAllBytes(dosja.resolve(dokumenti.emriNeDisk()));
            if (!sha256(permbajtja).equals(dokumenti.sha256())) {
                throw new GabimBiznesi(KodiPergjigjes.GABIM_SERVERI,
                        "Dokumenti \"" + dokumenti.emri() + "\" është dëmtuar në server.");
            }
            return new DokumentMePermbajtje(dokumenti.emri(), permbajtja);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void fshi(List<DokumentIRuajtur> dokumentet) {
        for (DokumentIRuajtur dokumenti : dokumentet) {
            try {
                Files.deleteIfExists(dosja.resolve(dokumenti.emriNeDisk()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    private static String sha256(byte[] bajtat) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bajtat));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() {
        punetoret.shutdown();
    }
}
