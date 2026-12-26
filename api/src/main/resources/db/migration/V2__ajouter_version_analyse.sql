-- Verrou optimiste pour détecter deux avis modifiés simultanément.
alter table analyses add column version bigint default 0 not null;
