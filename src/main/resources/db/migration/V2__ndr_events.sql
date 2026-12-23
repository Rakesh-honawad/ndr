create table ndr_events (
  ndr_id text primary key,
  awb text not null,
  payload jsonb not null,
  seen_at timestamptz not null default now()
);
