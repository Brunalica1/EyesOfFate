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
