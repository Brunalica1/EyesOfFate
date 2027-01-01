package com.eof

val LANGS = listOf("English", "Slovenščina", "Deutsch", "Español", "Français", "Italiano")

// sl|en|de|es|fr|it
private val ROWS = """
Ceste|Chests|Truhen|Cofres|Coffres|Forzieri
CESTE|CHESTS|TRUHEN|COFRES|COFFRES|FORZIERI
Oči|Eyes|Augen|Ojos|Yeux|Occhi
Avkcija|Auction|Auktion|Subasta|Enchères|Asta
AVKCIJA|AUCTION|AUKTION|SUBASTA|ENCHÈRES|ASTA
Opcije|Options|Optionen|Opciones|Options|Opzioni
OPCIJE|OPTIONS|OPTIONEN|OPCIONES|OPTIONS|OPZIONI
< Nazaj|< Back|< Zurück|< Atrás|< Retour|< Indietro
ZBIRKA|LIBRARY|SAMMLUNG|COLECCIÓN|COLLECTION|RACCOLTA
Odpri prvo cesto|Open your first chest|Öffne eine Truhe|Abre un cofre|Ouvre un coffre|Apri un forziere
Opremi|Equip|Anlegen|Equipar|Équiper|Equipaggia
OPREMLJENO|EQUIPPED|ANGELEGT|EQUIPADO|ÉQUIPÉ|IN USO
Začetna cena|Start price|Startpreis|Precio inicial|Prix de départ|Prezzo base
Trajanje|Duration|Dauer|Duración|Durée|Durata
Daj na avkcijo|Put on auction|Versteigern|Subastar|Mettre aux enchères|Metti all'asta
Redkost|Rarity|Seltenheit|Rareza|Rareté|Rarità
Barva|Color|Farbe|Color|Couleur|Colore
vse|all|alle|todo|tout|tutti
Najvišja cena|Max price|Höchstpreis|Precio máximo|Prix max|Prezzo massimo
IŠČI|SEARCH|SUCHEN|BUSCAR|CHERCHER|CERCA
PONUDBE|OFFERS|ANGEBOTE|OFERTAS|OFFRES|OFFERTE
PONUDBA|OFFER|ANGEBOT|OFERTA|OFFRE|OFFERTA
Filtri|Filters|Filter|Filtros|Filtres|Filtri
Tvoja ponudba|Your bid|Dein Gebot|Tu puja|Ton offre|La tua offerta
LICITIRAJ|BID|BIETEN|PUJAR|ENCHÉRIR|OFFRI
Vzemi ponudbo nazaj|Withdraw bid|Gebot zurückziehen|Retirar puja|Retirer l'offre|Ritira offerta
Umaknjeno|Withdrawn|Zurückgezogen|Retirada|Retirée|Ritirata
Vodiš!|You lead!|Du führst!|¡Vas ganando!|Tu mènes !|Sei in testa!
Vodi|Leader|Führt|Lidera|En tête|In testa
Mirovanje|Idle UI|Ruhemodus|Inactivo|Veille|Inattivo
Skrij vse|Hide all|Alles aus|Ocultar todo|Tout masquer|Nascondi tutto
Pusti denar|Coins only|Nur Münzen|Solo monedas|Pièces seules|Solo monete
Vedno vidno|Always show|Immer an|Siempre|Toujours|Sempre
Koda za pozabljeno geslo|Password recovery code|Wiederherstellungscode|Código de recuperación|Code de récupération|Codice di recupero
Kopiraj kodo|Copy code|Code kopieren|Copiar código|Copier le code|Copia codice
Kopirano|Copied|Kopiert|Copiado|Copié|Copiato
Odjava|Log out|Abmelden|Salir|Déconnexion|Esci
Uporabniško ime|Username|Benutzername|Usuario|Identifiant|Nome utente
Geslo|Password|Passwort|Contraseña|Mot de passe|Password
Novo geslo|New password|Neues Passwort|Nueva contraseña|Nouveau mot de passe|Nuova password
Registracija|Sign up|Registrieren|Registrarse|S'inscrire|Registrati
Prijava|Log in|Anmelden|Entrar|Connexion|Accedi
Spremeni geslo|Change password|Passwort ändern|Cambiar contraseña|Changer|Cambia password
Imam račun|I have an account|Ich habe ein Konto|Tengo cuenta|J'ai un compte|Ho un account
Nov račun|New account|Neues Konto|Cuenta nueva|Nouveau compte|Nuovo account
Pozabljeno geslo|Forgot password|Passwort vergessen|Olvidé la contraseña|Mot de passe oublié|Password dimenticata
Rdeča|Red|Rot|Rojo|Rouge|Rosso
Rumena|Yellow|Gelb|Amarillo|Jaune|Giallo
Zelena|Green|Grün|Verde|Vert|Verde
Turkizna|Cyan|Türkis|Turquesa|Turquoise|Turchese
Modra|Blue|Blau|Azul|Bleu|Blu
Vijolična|Purple|Lila|Morado|Violet|Viola
Oranžna|Orange|Orange|Naranja|Orange|Arancione
Roza|Pink|Pink|Rosa|Rose|Rosa
Bela|White|Weiß|Blanco|Blanc|Bianco
Ni povezave|No connection|Keine Verbindung|Sin conexión|Pas de connexion|Nessuna connessione
Premalo kovancev|Not enough coins|Zu wenig Münzen|Faltan monedas|Pas assez de pièces|Monete insufficienti
Napačni podatki|Wrong details|Falsche Daten|Datos erróneos|Données erronées|Dati errati
Ime je zasedeno ali prekratko|Name taken or too short|Name vergeben oder zu kurz|Nombre ocupado o corto|Nom pris ou trop court|Nome occupato o corto
Geslo: vsaj 6 znakov|Password: 6+ characters|Passwort: 6+ Zeichen|Contraseña: 6+|Mot de passe : 6+|Password: 6+
Preveč poskusov, počakaj 5 minut|Too many tries, wait 5 min|Zu oft, warte 5 Min|Espera 5 min|Attends 5 min|Attendi 5 min
Te oči so na avkciji|These eyes are on auction|Augen sind in Auktion|Están en subasta|Déjà aux enchères|Sono all'asta
Dosegel si 25 avkcij za danes|25 auctions per day reached|Tageslimit 25 erreicht|Límite diario: 25|Limite : 25 par jour|Limite: 25 al giorno
Opremljenih oči ne moreš prodati|Can't sell equipped eyes|Angelegte nicht verkäuflich|No vendas lo equipado|Yeux équipés invendables|Non vendibile se in uso
Avkcija je končana|Auction ended|Auktion beendet|Subasta terminada|Enchère terminée|Asta terminata
Najnižja ponudba je|Minimum bid is|Mindestgebot|Puja mínima|Offre minimale|Offerta minima
Ponudbe ne moreš več umakniti|Too late to withdraw|Rückzug nicht mehr möglich|Ya no puedes retirar|Trop tard pour retirer|Troppo tardi
Prijavi se znova|Log in again|Bitte neu anmelden|Vuelve a entrar|Reconnecte-toi|Accedi di nuovo
Napačna cena ali čas|Invalid price or time|Preis oder Zeit ungültig|Precio o tiempo inválido|Prix ou durée invalide|Prezzo o durata errati
""".trim().lines().map { it.split("|") }.associateBy { it[0] }

fun tr(s: String, lang: Int): String {
    val key = "Najnižja ponudba je"
    if (s.startsWith("$key ")) return tr(key, lang) + s.removePrefix(key)
    return ROWS[s]?.get(if (lang == 0) 1 else if (lang == 1) 0 else lang) ?: s
}
