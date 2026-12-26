-- Le message soumis n'a volontairement aucune colonne : seul le résultat est enregistré.
create table analyses (
    id uuid primary key,
    date_creation timestamp with time zone not null,
    score integer not null check (score between 0 and 100),
    niveau varchar(10) not null check (niveau in ('FAIBLE', 'SUSPECT', 'ELEVE')),
    mode varchar(10) not null check (mode in ('DEGRADE', 'COMPLET')),
    version_modele varchar(100),
    avis_correct boolean
);

create table signaux (
    analyse_id uuid not null references analyses (id),
    ordre integer not null,
    raison varchar(200) not null,
    primary key (analyse_id, ordre)
);
