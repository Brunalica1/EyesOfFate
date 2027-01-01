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
