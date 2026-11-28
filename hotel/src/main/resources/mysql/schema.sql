CREATE TABLE IF NOT EXISTS offre (
                                     id VARCHAR(64) PRIMARY KEY,
    numero_chambre VARCHAR(32) NOT NULL,
    capacite INT NOT NULL,
    debut DATE NOT NULL,
    fin DATE NOT NULL,
    prix_total DECIMAL(10, 2) NOT NULL,
    disponible BOOLEAN NOT NULL,
    version INT NOT NULL
    );

CREATE TABLE IF NOT EXISTS reservation (
                                           id VARCHAR(64) PRIMARY KEY,
    offre_id VARCHAR(64) NOT NULL,
    agence_id VARCHAR(64) NOT NULL,
    client_nom VARCHAR(120) NOT NULL,
    client_courriel VARCHAR(120) NOT NULL,
    personnes INT NOT NULL,
    statut VARCHAR(32) NOT NULL,
    cree_le VARCHAR(64) NOT NULL,
    version_res INT NOT NULL,
    cle_idempotence VARCHAR(128),
    empreinte VARCHAR(128),
    FOREIGN KEY (offre_id) REFERENCES offre(id),
    UNIQUE (agence_id, cle_idempotence)
    );
