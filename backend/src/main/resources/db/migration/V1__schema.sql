CREATE TABLE app_user (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username      text NOT NULL UNIQUE,
    password_hash text NOT NULL,
    full_name     text NOT NULL,
    role          text NOT NULL CHECK (role IN ('ADMIN', 'STAFF'))
);

CREATE TABLE framework_version (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    label        text NOT NULL UNIQUE,
    published_at timestamptz
);

CREATE TABLE area (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id bigint NOT NULL REFERENCES framework_version,
    code       text NOT NULL,
    name       text NOT NULL,
    icon       text NOT NULL,
    group_code text NOT NULL,
    position   int  NOT NULL,
    UNIQUE (version_id, code)
);

CREATE TABLE criterion (
    id         bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    area_id    bigint NOT NULL REFERENCES area,
    name       text NOT NULL,
    max_points int  NOT NULL CHECK (max_points > 0),
    position   int  NOT NULL
);

CREATE TABLE score_level (
    version_id bigint NOT NULL REFERENCES framework_version,
    min_points int    NOT NULL CHECK (min_points BETWEEN 0 AND 100),
    name       text   NOT NULL,
    PRIMARY KEY (version_id, min_points)
);

CREATE TABLE score (
    user_id      bigint NOT NULL REFERENCES app_user,
    criterion_id bigint NOT NULL REFERENCES criterion,
    points       int    NOT NULL CHECK (points >= 0),
    PRIMARY KEY (user_id, criterion_id)
);

CREATE TABLE task (
    id           bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      bigint NOT NULL REFERENCES app_user,
    criterion_id bigint NOT NULL REFERENCES criterion,
    description  text   NOT NULL,
    points       int    NOT NULL CHECK (points > 0),
    status       text   NOT NULL CHECK (status IN ('OPEN', 'WAITING', 'DONE')),
    due_date     date
);
