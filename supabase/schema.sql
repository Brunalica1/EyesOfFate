-- POZOR: izbriše stare testne račune in oči
drop table if exists items, players cascade;
drop function if exists register(), exists_code(text), state(text), market(text,text), buy(text,bigint,bigint), sell(text,bigint,bigint), _pid(text);
create extension if not exists pgcrypto with schema extensions;
create table players(id uuid primary key default gen_random_uuid(), name text unique not null, pass text not null,
 code text unique, rec text, coins bigint not null default 2000, last_claim timestamptz not null default now(),
 equipped bigint, day date, listed int not null default 0, fails int not null default 0, locked timestamptz);
create table items(id bigint generated always as identity primary key, owner uuid not null references players,
 rarity int, color int, shape int, pattern int, anim int, price bigint, ends timestamptz, bidder uuid references players);
alter table players enable row level security; alter table items enable row level security;
create function _key(n int) returns text language sql set search_path=public,extensions as
$$ select upper(encode(gen_random_bytes(n),'hex')) $$;
create function _a(i items,u uuid) returns json language sql stable as $$ select json_build_array(i.id,
 i.rarity+8*(i.color+1000*(i.shape+3*(i.pattern+1+501*i.anim::bigint))), coalesce(i.price,0),
 coalesce(extract(epoch from i.ends)::bigint,0), (i.bidder is not distinct from u)::int) $$;

create function _pid(p_code text) returns uuid language plpgsql security definer set search_path=public as $$
declare p players; it items; gain bigint;
begin
 perform pg_advisory_xact_lock(1); -- ena akcija naenkrat: brez dvojnih nakupov
 for it in select * from items where ends <= now() loop
  if it.bidder is not null then update players set coins=coins+it.price where id=it.owner; end if;
  update items set owner=coalesce(it.bidder,it.owner), price=null, ends=null, bidder=null where id=it.id;
 end loop;
 select * into p from players where code=p_code;
 if not found then raise exception 'Prijavi se znova'; end if;
 gain := floor(extract(epoch from now()-p.last_claim)/3.6);
 if gain>0 then update players set coins=coins+gain, last_claim=now() where id=p.id; end if;
 return p.id;
end $$;

create function auth(p_mode int, p_name text, p_pass text, p_rec text) returns json language plpgsql security definer set search_path=public,extensions as $$
declare p players; t text := _key(16);
begin
 p_name := lower(trim(p_name));
 if p_mode<>1 and length(p_pass)<6 then return json_build_object('error','Geslo: vsaj 6 znakov'); end if;
 select * into p from players where name=p_name for update;
 if p_mode=0 then
  if p.id is not null or length(p_name)<3 then return json_build_object('error','Ime je zasedeno ali prekratko'); end if;
  insert into players(name,pass,code,rec) values(p_name,crypt(p_pass,gen_salt('bf')),t,_key(8));
 else
  if p.locked>now() then return json_build_object('error','Preveč poskusov, počakaj 5 minut'); end if;
  if p.id is null or (p_mode=1 and p.pass<>crypt(p_pass,p.pass)) or (p_mode=2 and p.rec<>upper(trim(p_rec))) then
   update players set fails=fails+1, locked=case when fails>=4 then now()+interval '5 min' end where id=p.id;
   return json_build_object('error','Napačni podatki');
  end if;
  update players set code=t, fails=0, locked=null,
   pass=case when p_mode=2 then crypt(p_pass,gen_salt('bf')) else pass end,
   rec=case when p_mode=2 then _key(8) else rec end where id=p.id;
 end if;
 return json_build_object('code',t);
end $$;

create function state(p_code text, p_h text) returns json language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); j text;
begin
 select coalesce(json_agg(_a(i,u) order by rarity desc,id desc),'[]')::text into j from items i where owner=u;
 return (select json_build_object('c',coins,'e',equipped,'r',rec,'h',md5(j),
  'i',case when md5(j)<>p_h then j::json end) from players where id=u);
end $$;

create function open_chest(p_code text, p_tier int) returns json language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); cost bigint; r float := random(); rar int; it items;
begin
 cost := case p_tier when 0 then 1000 when 1 then 25000 when 2 then 100000 end;
 if cost is null then raise exception 'Neznana cesta'; end if;
 update players set coins=coins-cost where id=u and coins>=cost;
 if not found then raise exception 'Premalo kovancev'; end if;
 if random() < (case when p_tier=2 then .01 else .001 end) then rar:=7;
 elsif p_tier=0 then rar:=case when r<.75 then 0 when r<.95 then 1 when r<.995 then 2 else 3 end;
 elsif p_tier=1 then rar:=case when r<.45 then 2 when r<.8 then 3 when r<.95 then 4 when r<.99 then 5 else 6 end;
 else rar:=case when r<.4 then 3 when r<.7 then 4 when r<.9 then 5 else 6 end; end if;
 insert into items(owner,rarity,color,shape,pattern,anim) values(u,rar,floor(random()*1000),floor(random()*3),
  case when rar=7 then floor(random()*500) else -1 end, floor(random()*500)) returning * into it;
 return _a(it,u);
end $$;

create function equip(p_code text, p_item bigint) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code);
begin
 update players set equipped=p_item where id=u and exists(select 1 from items where id=p_item and owner=u and ends is null);
 if not found then raise exception 'Te oči so na avkciji'; end if;
end $$;

create function sell(p_code text, p_item bigint, p_price bigint, p_hours int) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); today date := current_date;
begin
 if p_price is null or p_price<1 or p_price>1000000000 or p_hours not between 1 and 25 then raise exception 'Napačna cena ali čas'; end if;
 update players set listed=case when day=today then listed+1 else 1 end, day=today
  where id=u and (day is distinct from today or listed<25);
 if not found then raise exception 'Dosegel si 25 avkcij za danes'; end if;
 update items set price=p_price, ends=now()+p_hours*interval '1 hour' where id=p_item and owner=u and ends is null
  and id is distinct from (select equipped from players where id=u);
 if not found then raise exception 'Opremljenih oči ne moreš prodati'; end if;
end $$;

create function bid(p_code text, p_item bigint, p_amount bigint) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); it items; low bigint;
begin
 select * into it from items where id=p_item and ends>now() and owner<>u;
 if not found then raise exception 'Avkcija je končana'; end if;
 low := it.price + case when it.bidder is null then 0 else greatest(1,it.price/20) end;
 if p_amount is null or p_amount<low then raise exception 'Najnižja ponudba je %', low; end if;
 if it.bidder is not null then update players set coins=coins+it.price where id=it.bidder; end if;
 update players set coins=coins-p_amount where id=u and coins>=p_amount;
 if not found then raise exception 'Premalo kovancev'; end if;
 update items set price=p_amount, bidder=u where id=p_item;
end $$;

create function market(p_code text, p_rar int, p_col int, p_max bigint) returns json language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code);
begin
 return (select coalesce(json_agg(x.j order by x.ends),'[]') from (select _a(i,u) j, ends from items i
  where ends>now() and owner<>u and (p_rar<0 or rarity=p_rar) and (p_max=0 or price<=p_max)
  and (p_col<0 or floor(mod((color*137.508+30)::numeric,360)/60)=p_col) order by ends limit 20) x);
end $$;
grant execute on all functions in schema public to anon;
revoke execute on function _pid(text) from public, anon, authenticated;

alter table items add column if not exists start bigint;
create or replace function _a(i items,u uuid) returns json language sql stable as $$ select json_build_array(i.id,
 i.rarity+8*(i.color+1000*(i.shape+3*(i.pattern+1+501*i.anim::bigint))), coalesce(i.price,0),
 coalesce(extract(epoch from i.ends)::bigint,0), (i.bidder is not distinct from u)::int,
 (select name from players where id=i.bidder)) $$;
-- 1500 kovancev na uro (prej 1000)
create or replace function _pid(p_code text) returns uuid language plpgsql security definer set search_path=public as $$
declare p players; it items; gain bigint;
begin
 perform pg_advisory_xact_lock(1);
 for it in select * from items where ends <= now() loop
  if it.bidder is not null then update players set coins=coins+it.price where id=it.owner; end if;
  update items set owner=coalesce(it.bidder,it.owner), price=null, ends=null, bidder=null where id=it.id;
 end loop;
 select * into p from players where code=p_code;
 if not found then raise exception 'Prijavi se znova'; end if;
 gain := floor(extract(epoch from now()-p.last_claim)/2.4);
 if gain>0 then update players set coins=coins+gain, last_claim=now() where id=p.id; end if;
 return p.id;
end $$;
create or replace function bid(p_code text, p_item bigint, p_amount bigint) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); it items; low bigint;
begin
 select * into it from items where id=p_item and ends>now() and owner<>u;
 if not found then raise exception 'Avkcija je končana'; end if;
 low := it.price + case when it.bidder is null then 0 else greatest(1,it.price/20) end;
 if p_amount is null or p_amount<low then raise exception 'Najnižja ponudba je %', low; end if;
 if it.bidder is not null then update players set coins=coins+it.price where id=it.bidder; end if;
 update players set coins=coins-p_amount where id=u and coins>=p_amount;
 if not found then raise exception 'Premalo kovancev'; end if;
 update items set start=case when bidder is null then price else start end, price=p_amount, bidder=u where id=p_item;
end $$;
create or replace function retract(p_code text, p_item bigint) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code); it items;
begin
 select * into it from items where id=p_item and bidder=u and ends>now()+interval '5 min';
 if not found then raise exception 'Ponudbe ne moreš več umakniti'; end if;
 update players set coins=coins+it.price where id=u;
 update items set price=coalesce(start,price), bidder=null where id=p_item;
end $$;
revoke execute on function _pid(text) from public, anon, authenticated;
grant execute on function retract(text,bigint) to anon;

alter table players add column if not exists bot boolean not null default false;
create table if not exists botclock(t timestamptz not null);
alter table botclock enable row level security;
insert into botclock select '-infinity' where not exists(select 1 from botclock);
insert into players(name,pass,rec,coins,bot)
 select n, extensions.crypt(gen_random_uuid()::text, extensions.gen_salt('bf')), gen_random_uuid()::text, 1000000000000, true
 from unnest(string_to_array('luka,maja92,nik,sara_k,jan,eva,tilen,nina7,marko,ana,zan,lara,jure,tjasa,rok,emma,liam,noah99,mia,leon,sofia,lucas,oliver,julia,max_88,lena,paul,clara,hugo,alice,marco,giulia,pablo,lucia,diego,chloe,adam,zala,filip,petra,david,laura,kevin,nora,alex,ines,mateo,vid,hana,tom_w',',')) n
 on conflict (name) do nothing;

create or replace function _bots() returns void language plpgsql security definer set search_path=public as $$
declare cap bigint[] := array[400,800,2500,8000,20000,50000,120000,300000]; b uuid; it items; r int; k float;
begin
 update botclock set t=now() where t < now()-interval '5 min';
 if not found then return; end if;
 delete from items where ends is null and owner in (select id from players where bot);
 for i in 1..3 loop
  exit when (select count(*) from items join players p on p.id=owner where p.bot and ends is not null) >= 20;
  k := random(); r := case when k<.4 then 0 when k<.65 then 1 when k<.82 then 2 when k<.92 then 3 when k<.97 then 4 when k<.99 then 5 else 6 end;
  select id into b from players where bot order by random() limit 1;
  -- cena botov je vedno višja od tega, kar boti plačajo, da se ne da služiti s preprodajo
  insert into items(owner,rarity,color,shape,pattern,anim,price,ends) values(b,r,floor(random()*1000),floor(random()*3),-1,
   floor(random()*500), (cap[r+1]*(1.1+random()*.5))::bigint, now()+(1+random()*24)*interval '1 hour');
 end loop;
 if random() < .3 then
  select i.* into it from items i join players p on p.id=i.owner where not p.bot and i.bidder is null and i.ends>now()
   and i.price <= cap[i.rarity+1]*(.5+random()*.5) order by random() limit 1;
  if found then
   select id into b from players where bot order by random() limit 1;
   update players set coins=coins-it.price where id=b;
   update items set start=price, bidder=b where id=it.id;
  end if;
 end if;
end $$;

create or replace function _pid(p_code text) returns uuid language plpgsql security definer set search_path=public as $$
declare p players; it items; gain bigint;
begin
 perform pg_advisory_xact_lock(1);
 for it in select * from items where ends <= now() loop
  if it.bidder is not null then update players set coins=coins+it.price where id=it.owner; end if;
  update items set owner=coalesce(it.bidder,it.owner), price=null, ends=null, bidder=null where id=it.id;
 end loop;
 perform _bots();
 select * into p from players where code=p_code;
 if not found then raise exception 'Prijavi se znova'; end if;
 gain := floor(extract(epoch from now()-p.last_claim)/2.4);
 if gain>0 then update players set coins=coins+gain, last_claim=now() where id=p.id; end if;
 return p.id;
end $$;
revoke execute on function _bots(), _pid(text) from public, anon, authenticated;
do $$ begin for i in 1..7 loop update botclock set t='-infinity'; perform _bots(); end loop; end $$;

create or replace function delete_account(p_code text) returns void language plpgsql security definer set search_path=public as $$
declare u uuid := _pid(p_code);
begin
 update players p set coins=coins+(select coalesce(sum(price),0) from items where owner=u and bidder=p.id)
  where id in (select bidder from items where owner=u);
 update items set price=coalesce(start,price), bidder=null where bidder=u;
 delete from items where owner=u;
 delete from players where id=u;
end $$;
grant execute on function delete_account(text) to anon;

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
