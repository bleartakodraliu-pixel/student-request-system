# Sistemi Elektronik i Kërkesave të Studentëve

Projekti 04, Programimi i distribuar. Aplikacion Client–Server në Java: studenti paraqet kërkesë,
administrata e shqyrton, përgjegjësi vendos me arsyetim dhe studenti njoftohet në kohë reale.

## Çka duhet

Vetëm **JDK 17 ose më i ri** (`java -version`). Bibliotekat janë brenda në `lib/`, databaza krijohet vetë.

## Nisja

Skriptet për macOS/Linux janë `.sh`, për Windows `.bat`. Ekzekutohen nga dosja e projektit, secili në terminal të vet.

| Hapi | macOS / Linux | Windows |
| --- | --- | --- |
| 1. Ndërto | `skriptet/nderto.sh` | `skriptet\nderto.bat` |
| 2. Nis serverin | `skriptet/serveri.sh` | `skriptet\serveri.bat` |
| 3. Nis tre klientë (tri herë) | `skriptet/klienti.sh` | `skriptet\klienti.bat` |

Pas çdo ndryshimi në kod: mbylli serverin dhe klientët, ekzekuto `nderto`, pastaj nisi përsëri.

Porti është 5555. Për port tjetër: `skriptet/serveri.sh 6000` dhe `skriptet/klienti.sh localhost 6000`.
Për klient në kompjuter tjetër: `skriptet/klienti.sh <IP e serverit>`.

## Përdoruesit e testimit

| Përdoruesi | Fjalëkalimi | Roli |
| --- | --- | --- |
| `student1` … `student10` | `Student123!` | Student |
| `admin1` … `admin3` | `Admin123!` | Administrata |
| `pergjegjes1`, `pergjegjes2` | `Pergjegjes123!` | Përgjegjësi |

## Skenarët e demonstrimit

**Normal.** Kyçu si `student1`, `admin1` dhe `pergjegjes1` në tre klientë.
Studenti: *Kërkesë e re* → administrata: *Merr në shqyrtim*, *Dërgo te përgjegjësi…* → përgjegjësi: *Aprovo…* ose
*Refuzo…* me arsyetim. Çdo hap shihet menjëherë te të tjerët.

**Konkurrues.** Me serverin dhe tre klientët hapur, ekzekuto `skriptet/simulimi.sh`. Dhjetë studentë paraqesin
paralelisht, tre zyrtarë garojnë për të njëjtat kërkesa, dy përgjegjës vendosin në të kundërt. Dritaret përditësohen vetë.

**Gabimi.** Mbylle një klient me forcë, ose ndale serverin me `Ctrl+C` dhe nise përsëri: klientët rilidhen vetë.
Veprimet e paautorizuara dhe mesazhet e pavlefshme i mbulojnë testet.

## Testet

`skriptet/testet.sh` (ose `.bat`) ekzekuton 16 teste me server të vërtetë mbi TCP. Nuk e prekin databazën e serverit.

## Dosjet

| Dosja | Përmbajtja |
| --- | --- |
| `src/main/java/.../common` | Modeli dhe protokolli, të përbashkët për të dyja palët |
| `src/main/java/.../server` | `rrjeti`, `logjika`, `db` |
| `src/main/java/.../client` | `rrjeti`, `gui`, simulimi |
| `src/main/resources/db/schema.sql` | Skripti i databazës |
| `src/test` | Testet |
| `dokumentimi` | Dokumentimi teknik |
| `data` | Krijohet nga serveri: databaza dhe dokumentet. Fshije për të nisur nga e para |
