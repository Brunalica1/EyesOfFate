create table players(id uuid primary key default gen_random_uuid(), code text unique not null,
  coins bigint not null default 2000, last_claim timestamptz not null default now(), equipped bigint);
create table items(id bigint generated always as identity primary key, owner uuid not null references players,
  rarity int, color int, shape int, pattern int, anim int, price bigint check (price > 0));
alter table players enable row level security;
alter table items enable row level security;

create function _pid(p_code text) returns uuid language plpgsql security definer set search_path=public as $$
declare p players; gain bigint;
begin
  select * into p from players where code = p_code for update;
  if not found then raise exception 'Napačna koda'; end if;
  gain := floor(extract(epoch from now() - p.last_claim) / 3.6);
  if gain > 0 then update players set coins = coins + gain, last_claim = now() where id = p.id; end if;
  return p.id;
end $$;
revoke execute on function _pid from public, anon, authenticated;

create function register() returns json language plpgsql security definer set search_path=public as $$
declare c text := upper(substr(replace(gen_random_uuid()::text,'-',''),1,16));
begin insert into players(code) values (c); return json_build_object('code', c); end $$;

create function exists_code(p_code text) returns boolean language sql security definer set search_path=public as
$$ select exists(select 1 from players where code = p_code) $$;

create function state(p_code text) returns json language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code);
begin
  return (select json_build_object('coins', coins, 'equipped', equipped, 'items',
    coalesce((select json_agg(i order by i.rarity desc, i.id desc) from items i where owner = u), '[]'))
    from players where id = u);
end $$;

create function open_chest(p_code text, p_tier int) returns json language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); cost bigint; chance float; r float := random(); rar int; it items;
begin
  cost := case p_tier when 0 then 1000 when 1 then 25000 when 2 then 100000 end;
  chance := case when p_tier = 2 then 0.01 else 0.001 end;
  if cost is null then raise exception 'Neznana cesta'; end if;
  update players set coins = coins - cost where id = u and coins >= cost;
  if not found then raise exception 'Premalo kovancev'; end if;
  if random() < chance then rar := 7;
  elsif p_tier = 0 then rar := case when r<.75 then 0 when r<.95 then 1 when r<.995 then 2 else 3 end;
  elsif p_tier = 1 then rar := case when r<.45 then 2 when r<.80 then 3 when r<.95 then 4 when r<.99 then 5 else 6 end;
  else rar := case when r<.40 then 3 when r<.70 then 4 when r<.90 then 5 else 6 end;
  end if;
  insert into items(owner,rarity,color,shape,pattern,anim) values (u, rar, floor(random()*500),
    floor(random()*3), case when rar=7 then floor(random()*500) else -1 end, floor(random()*500)) returning * into it;
  return row_to_json(it);
end $$;

create function equip(p_code text, p_item bigint) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code);
begin
  update players set equipped = p_item where id = u
    and exists(select 1 from items where id = p_item and owner = u and price is null);
  if not found then raise exception 'Najprej umakni z marketa'; end if;
end $$;

create function sell(p_code text, p_item bigint, p_price bigint) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code);
begin
  update items set price = p_price where id = p_item and owner = u
    and id is distinct from (select equipped from players where id = u);
  if not found then raise exception 'Opremljenih oči ne moreš prodati'; end if;
end $$;

create function market(p_code text, p_q text) returns json language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code);
  names text[] := array['common','uncommon','rare','epic','legendary','mythic','ultra rare','pattern'];
begin
  return (select coalesce(json_agg(x), '[]') from (select id,rarity,color,shape,pattern,anim,price from items
    where price is not null and owner <> u and (p_q = '' or names[rarity+1] = lower(p_q)
      or (color+1)::text = p_q or (pattern+1)::text = p_q)
    order by price limit 50) x);
end $$;

create function buy(p_code text, p_item bigint, p_price bigint) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); it items;
begin
  select * into it from items where id = p_item for update;
  if it.price is distinct from p_price or it.owner = u then raise exception 'Ponudba ni več na voljo'; end if;
  update players set coins = coins - it.price where id = u and coins >= it.price;
  if not found then raise exception 'Premalo kovancev'; end if;
  update players set coins = coins + it.price where id = it.owner;
  update items set owner = u, price = null where id = it.id;
end $$;
