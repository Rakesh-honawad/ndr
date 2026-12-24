create function log_message() returns trigger language plpgsql as $$
begin
  insert into timeline (conversation_id, event) values (new.conversation_id, 'message from ' || new.sender);
  return new;
end $$;
create trigger messages_log after insert on messages for each row execute function log_message();

create function log_state() returns trigger language plpgsql as $$
begin
  insert into timeline (conversation_id, event) values (new.id, 'state ' || new.state);
  return new;
end $$;
create trigger conversations_log after update of state on conversations
  for each row when (old.state is distinct from new.state) execute function log_state();
