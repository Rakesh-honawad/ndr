create table conversations (
  id uuid primary key,
  awb text not null,
  ndr_id text not null,
  tenant_key_enc text not null,
  state text not null,
  language text,
  pending jsonb,            -- details awaiting "yes"
  decision_no int not null default 0,
  remind_at timestamptz,
  unique (tenant_key_enc, ndr_id) -- encrypt deterministically
);

create table messages (
  id bigserial primary key,
  conversation_id uuid references conversations,
  sender text not null,     -- customer, agent, human
  body text not null,
  created_at timestamptz default now()
);

create table outbox (
  idempotency_key text primary key,
  conversation_id uuid references conversations,
  action text not null,
  payload jsonb not null,
  status text not null,     -- pending, done, failed
  attempts int default 0
);

create table timeline (
  id bigserial primary key,
  conversation_id uuid references conversations,
  event text not null,
  detail jsonb,
  created_at timestamptz default now()
);