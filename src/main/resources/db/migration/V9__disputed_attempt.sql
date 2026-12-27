-- set once, when the customer first says the courier never came or called
alter table conversations add column disputed_at timestamptz;
