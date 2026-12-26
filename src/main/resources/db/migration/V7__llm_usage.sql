create table llm_usage (
  id bigserial primary key,
  conversation_id uuid references conversations,
  input_tokens int not null,
  output_tokens int not null,
  calls int not null,
  created_at timestamptz not null default now()
);
