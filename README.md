# Glimzo
1. Supabase > SQL Editor: prilepi `supabase/schema.sql` in klikni Run (izbriše stare testne podatke).
2. Na GitHub naloži vsebino te mape. Secrets SUPABASE_URL in SUPABASE_KEY ostaneta.
3. Actions > Build APK, prenesi artefakt in namesti APK.

## Google Play (.aab)
1. Ustvari ključ (potrebuješ Javo) in ga shrani na varno:
   keytool -genkeypair -keystore glimzo.jks -alias glimzo -keyalg RSA -keysize 2048 -validity 10000
2. PowerShell: [Convert]::ToBase64String([IO.File]::ReadAllBytes("glimzo.jks")) | Set-Clipboard
3. GitHub Secrets: KEYSTORE_BASE64 (prilepi) in KEYSTORE_PASSWORD. Datoteke .jks nikoli ne nalagaj v repozitorij.
4. V terms.txt in store/privacy.md vpiši ime in e-pošto ter objavi politiko zasebnosti na spletni strani.
