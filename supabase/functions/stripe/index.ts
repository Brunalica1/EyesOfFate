import Stripe from "npm:stripe@17.7.0";
const stripe = new Stripe("unused");
const PACKS: Record<number, number> = { 100: 25000, 300: 100000, 1000: 2000000 }; // centi USD -> kovanci

Deno.serve(async (req) => {
  let event;
  try {
    event = await stripe.webhooks.constructEventAsync(await req.text(),
      req.headers.get("stripe-signature")!, Deno.env.get("STRIPE_WEBHOOK_SECRET")!);
  } catch { return new Response("bad signature", { status: 400 }); }
  if (!["checkout.session.completed", "checkout.session.async_payment_succeeded"].includes(event.type)) return new Response("ok");
  const s = event.data.object as any;
  const c = s.currency_conversion;
  const coins = PACKS[c?.amount_subtotal ?? s.amount_subtotal];
  if (s.payment_status !== "paid" || !s.client_reference_id || !coins || (c?.source_currency ?? s.currency) !== "usd") return new Response("ignored");
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const r = await fetch(Deno.env.get("SUPABASE_URL") + "/rest/v1/rpc/credit", {
    method: "POST",
    headers: { apikey: key, Authorization: "Bearer " + key, "Content-Type": "application/json" },
    body: JSON.stringify({ p_session: s.id, p_player: s.client_reference_id, p_coins: coins }),
  });
  return new Response(r.ok ? "ok" : "error", { status: r.ok ? 200 : 500 });
});
