-- A post and its photos (ADR-0039). The author is the Keycloak subject (ADR-0026).
CREATE TABLE post (
    id         uuid        PRIMARY KEY,
    author_id  uuid        NOT NULL,
    created_at timestamptz NOT NULL
);

-- One row per upload. The id is also the uploadId and names the photo's files.
CREATE TABLE photo (
    id         uuid        PRIMARY KEY,
    owner_id   uuid        NOT NULL,
    status     text        NOT NULL
        CONSTRAINT photo_status_check CHECK (status IN ('PENDING', 'PROCESSING', 'READY', 'USED', 'RETIRED')),
    created_at timestamptz NOT NULL,
    -- The size of the large JPEG, known once both files are stored.
    width      integer     CONSTRAINT photo_width_check CHECK (width > 0),
    height     integer     CONSTRAINT photo_height_check CHECK (height > 0),
    post_id    uuid        REFERENCES post (id),
    place      smallint    CONSTRAINT photo_place_check CHECK (place BETWEEN 0 AND 9),
    -- Also the index of the foreign key, and of reading a post's photos.
    CONSTRAINT photo_post_id_place_key UNIQUE (post_id, place),
    CONSTRAINT photo_used_check CHECK (
        (status = 'USED') = (post_id IS NOT NULL) AND (status = 'USED') = (place IS NOT NULL)),
    CONSTRAINT photo_size_check CHECK (
        status NOT IN ('READY', 'USED') OR (width IS NOT NULL AND height IS NOT NULL))
);
