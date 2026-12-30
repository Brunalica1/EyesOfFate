# Eyes of Fate

1. Na supabase.com ustvari brezplačen projekt. V SQL Editor prilepi `supabase/schema.sql` in klikni Run.
2. Na github.com ustvari repozitorij in vanj naloži vsebino te mape (tudi skrito mapo `.github`).
3. Settings > Secrets and variables > Actions: dodaj `SUPABASE_URL` (https://xxxx.supabase.co, brez / na koncu)
   in `SUPABASE_KEY` (anon / publishable ključ, NIKOLI service_role).
4. Actions > Build APK > Run workflow. Ko konča, prenesi artefakt `EyesOfFate`, razpakiraj in namesti APK
   (telefon mora dovoliti namestitev iz neznanih virov).

Pred namestitvijo novejšega builda si shrani kodo: debug APK ima vsakič drug podpis, zato je treba staro aplikacijo odstraniti.

Brezplačni Supabase projekt se po daljši neaktivnosti lahko začasno ustavi; obudiš ga na njihovi strani.
