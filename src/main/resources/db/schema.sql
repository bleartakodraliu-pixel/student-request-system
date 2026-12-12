-- Skema e databazës (SQLite) për Sistemin Elektronik të Kërkesave të Studentëve.
-- Serveri e ekzekuton vetë këtë skript në çdo nisje; IF NOT EXISTS i ruan të dhënat ekzistuese.
-- Mund të ekzekutohet edhe me dorë:  sqlite3 kerkesat.db < schema.sql

CREATE TABLE IF NOT EXISTS perdoruesit (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    username          TEXT    NOT NULL UNIQUE COLLATE NOCASE,
    emri_plote        TEXT    NOT NULL,
    roli              TEXT    NOT NULL CHECK (roli IN ('STUDENT', 'ADMINISTRATE', 'PERGJEGJES')),
    fjalekalimi_hash  TEXT    NOT NULL
);

CREATE TABLE IF NOT EXISTS kerkesat (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    kodi_klientit     TEXT    NOT NULL UNIQUE,           -- pengon dyfishimin kur klienti e ridërgon formularin
    studenti_id       INTEGER NOT NULL REFERENCES perdoruesit (id),
    lloji             TEXT    NOT NULL,
    pershkrimi        TEXT    NOT NULL,
    statusi           TEXT    NOT NULL CHECK (statusi IN ('PARAQITUR', 'NE_SHQYRTIM', 'KERKON_PLOTESIM',
                                                          'TE_PERGJEGJESI', 'APROVUAR', 'REFUZUAR')),
    versioni          INTEGER NOT NULL DEFAULT 1,        -- rritet me çdo ndryshim statusi
    administratori_id INTEGER REFERENCES perdoruesit (id),
    krijuar           TEXT    NOT NULL,
    ndryshuar         TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_kerkesat_studenti ON kerkesat (studenti_id);
CREATE INDEX IF NOT EXISTS idx_kerkesat_statusi ON kerkesat (statusi);

CREATE TABLE IF NOT EXISTS kerkesa_fushat (
    kerkesa_id        INTEGER NOT NULL REFERENCES kerkesat (id),
    celesi            TEXT    NOT NULL,
    vlera             TEXT    NOT NULL,
    PRIMARY KEY (kerkesa_id, celesi)
);

-- Vetë skedarët ruhen në disk; këtu ruhet vetëm metadata.
CREATE TABLE IF NOT EXISTS dokumentet (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    kerkesa_id        INTEGER NOT NULL REFERENCES kerkesat (id),
    emri              TEXT    NOT NULL,
    emri_ne_disk      TEXT    NOT NULL UNIQUE,
    madhesia          INTEGER NOT NULL,
    sha256            TEXT    NOT NULL,
    ngarkuar          TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_dokumentet_kerkesa ON dokumentet (kerkesa_id);

-- Çelësi primar është vetë kërkesa: databaza nuk lejon dy vendime për të njëjtën kërkesë.
CREATE TABLE IF NOT EXISTS vendimet (
    kerkesa_id        INTEGER PRIMARY KEY REFERENCES kerkesat (id),
    pergjegjesi_id    INTEGER NOT NULL REFERENCES perdoruesit (id),
    vendimi           TEXT    NOT NULL CHECK (vendimi IN ('APROVUAR', 'REFUZUAR')),
    arsyetimi         TEXT    NOT NULL CHECK (length(trim(arsyetimi)) > 0),
    koha              TEXT    NOT NULL
);

-- Historiku i komunikimeve: ndryshimet e statusit dhe mesazhet.
CREATE TABLE IF NOT EXISTS historiku (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    kerkesa_id        INTEGER NOT NULL REFERENCES kerkesat (id),
    autori_id         INTEGER NOT NULL REFERENCES perdoruesit (id),
    lloji             TEXT    NOT NULL CHECK (lloji IN ('STATUS', 'MESAZH')),
    statusi_ri        TEXT,
    teksti            TEXT    NOT NULL,
    koha              TEXT    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_historiku_kerkesa ON historiku (kerkesa_id);

CREATE TABLE IF NOT EXISTS njoftimet (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    perdoruesi_id     INTEGER NOT NULL REFERENCES perdoruesit (id),
    kerkesa_id        INTEGER NOT NULL REFERENCES kerkesat (id),
    teksti            TEXT    NOT NULL,
    koha              TEXT    NOT NULL,
    lexuar            INTEGER NOT NULL DEFAULT 0 CHECK (lexuar IN (0, 1))
);
CREATE INDEX IF NOT EXISTS idx_njoftimet_perdoruesi ON njoftimet (perdoruesi_id);

-- Gjurma e operacioneve të rëndësishme, përfshirë tentimet e refuzuara.
CREATE TABLE IF NOT EXISTS auditimi (
    id                INTEGER PRIMARY KEY AUTOINCREMENT,
    koha              TEXT    NOT NULL,
    perdoruesi        TEXT    NOT NULL,
    adresa            TEXT    NOT NULL,
    veprimi           TEXT    NOT NULL,
    rezultati         TEXT    NOT NULL,
    detaje            TEXT    NOT NULL
);
