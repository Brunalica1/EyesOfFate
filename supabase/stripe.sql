create table if not exists payments(id text primary key, player uuid not null, coins bigint not null, at timestamptz default now());
alter table payments enable row level security;
create or replace function pay_ref(p_code text) returns uuid language sql security definer set search_path=public as $$ select _pid(p_code) $$;
create or replace function credit(p_session text, p_player uuid, p_coins bigint) returns void language plpgsql security definer set search_path=public as $$
begin
 insert into payments(id,player,coins) values(p_session,p_player,p_coins) on conflict do nothing;
 if not found then return; end if;
 update players set coins=coins+p_coins where id=p_player;
 if not found then raise exception 'unknown player'; end if;
end $$;
revoke execute on function credit(text,uuid,bigint) from public, anon, authenticated;
grant execute on function credit(text,uuid,bigint) to service_role;
grant execute on function pay_ref(text) to anon;
