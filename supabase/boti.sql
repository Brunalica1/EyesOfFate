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
