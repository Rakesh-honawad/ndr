create table ai_log (
  id bigserial primary key,
  conversation_id uuid references conversations,
  sent text not null,       -- exactly the masked text the model received
  result text not null,
  created_at timestamptz not null default now()
);
