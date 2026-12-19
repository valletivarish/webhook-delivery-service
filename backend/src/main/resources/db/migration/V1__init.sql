create table endpoints (
    id          uuid primary key,
    url         varchar(2048) not null,
    description varchar(255),
    -- comma separated, '*' means every event type
    event_types varchar(1024) not null default '*',
    secret      varchar(128)  not null,
    active      boolean       not null default true,
    created_at  timestamptz   not null
);

create table events (
    id              uuid primary key,
    type            varchar(255) not null,
    payload         jsonb        not null,
    idempotency_key varchar(255) unique,
    created_at      timestamptz  not null
);

-- written in the same transaction as the event, published to Kafka by OutboxRelay
create table outbox (
    id           bigserial primary key,
    event_id     uuid        not null references events (id),
    created_at   timestamptz not null default now(),
    published_at timestamptz
);
create index outbox_unpublished_idx on outbox (id) where published_at is null;

create table deliveries (
    id               uuid primary key,
    event_id         uuid        not null references events (id),
    endpoint_id      uuid        not null references endpoints (id) on delete cascade,
    status           varchar(20) not null,
    attempt_count    int         not null default 0,
    next_attempt_at  timestamptz,
    last_status_code int,
    last_error       varchar(1000),
    created_at       timestamptz not null,
    updated_at       timestamptz not null,
    -- the Kafka consumer can see the same message twice; this keeps fan-out idempotent
    unique (event_id, endpoint_id)
);
create index deliveries_due_idx on deliveries (next_attempt_at) where status = 'PENDING';
create index deliveries_created_idx on deliveries (created_at desc);
create index deliveries_endpoint_idx on deliveries (endpoint_id, status);

create table delivery_attempts (
    id            bigserial primary key,
    delivery_id   uuid        not null references deliveries (id) on delete cascade,
    attempted_at  timestamptz not null,
    status_code   int,
    duration_ms   bigint      not null,
    error         varchar(1000),
    response_body varchar(1000)
);
create index delivery_attempts_delivery_idx on delivery_attempts (delivery_id, attempted_at);
