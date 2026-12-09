# RückenPlan im Google Play Store veröffentlichen

Schritt für Schritt, von der leeren Play Console bis zur fertigen App im Store. Die Play Console findest du unter https://play.google.com/console. Am Computer geht es am bequemsten, die meisten Schritte klappen aber auch im Handy-Browser.

**Zeitplan:** Bei privaten Entwicklerkonten, die nach dem 13. November 2023 angelegt wurden, verlangt Google vor der Veröffentlichung einen **geschlossenen Test mit mindestens 12 Testern über 14 Tage am Stück**. Plane daher etwa **3 bis 4 Wochen** ein:

1. App anlegen und Formulare ausfüllen (ca. 1 Stunde)
2. Geschlossener Test mit 12+ Testern (14 Tage)
3. Zugriff auf die Produktion beantragen (Google prüft, meist wenige Tage)
4. Veröffentlichen (Google prüft erneut, meist 1–3 Tage)

---

## 1. App anlegen

**Start › „App erstellen“**

| Feld | Eingabe |
|---|---|
| App-Name | `RückenPlan – Rückenübungen` |
| Standardsprache | Deutsch – de-DE |
| App oder Spiel | App |
| Kostenlos oder kostenpflichtig | Kostenlos (lässt sich später nicht mehr auf kostenpflichtig ändern) |
| Erklärungen | Beide Haken setzen (Programmrichtlinien, US-Exportgesetze) |

## 2. App-Inhalte (Pflichtformulare)

Zu finden unter **Richtlinien und Programme › App-Inhalte** (im Dashboard auch als Aufgabenliste „App einrichten“). Die Antworten für RückenPlan:

### Datenschutzerklärung
```
https://github.com/moster803/FitPlan/blob/HEAD/docs/datenschutz.md
```
Die Seite ist erst erreichbar, wenn diese Änderungen auf dem Standard-Branch liegen (siehe Schritt 4).

### App-Zugriff
„Alle Funktionen sind ohne besondere Zugriffsrechte verfügbar“: Es gibt kein Konto und keinen Login.

### Werbung
„Nein, meine App enthält keine Werbung.“

### Einstufung des Inhalts (Fragebogen)
- E-Mail-Adresse angeben, Kategorie **„Alle anderen App-Typen“**
- Alle Fragen zu Gewalt, Sexualität, Sprache, Drogen, Glücksspiel usw. mit **Nein** beantworten
- Nutzer können nicht miteinander kommunizieren, keine Inhalte teilen und den Standort nicht teilen: **Nein**
- Keine digitalen Käufe: **Nein**
- Ergebnis: voraussichtlich USK ab 0 Jahren / PEGI 3

### Zielgruppe
- Altersgruppe: **18 Jahre und älter**. Bei jüngeren Zielgruppen gelten Googles strengere Familien-Richtlinien, und Supplements sind ohnehin ein Erwachsenen-Thema.
- „Könnte deine App Kinder ansprechen?“: **Nein**

### Datensicherheit
- „Erhebt oder teilt deine App erforderliche Nutzerdatentypen?“: **Nein**
- Begründung: RückenPlan hat keine Internet-Berechtigung, alle Daten bleiben auf dem Handy.
- Ergebnis im Store: „Keine Daten erhoben“ und „Keine Daten an Dritte weitergegeben“.

### Werbe-ID
„Verwendet deine App eine Werbe-ID?“: **Nein**

### Gesundheits-Apps
Die Kategorien für Fitness bzw. Bewegung ankreuzen (z. B. „Aktivität und Fitness“). Für die Supplement-Erinnerungen gegebenenfalls zusätzlich Ernährung. RückenPlan ist **kein** Medizinprodukt und stellt keine Diagnosen.

### Weitere Fragen
- Behörden-App: **Nein**
- Finanzfunktionen: **Keine**
- Nachrichten-App: **Nein**
- Fragt Google nach den **exakten Weckern** (Berechtigung `SCHEDULE_EXACT_ALARM`): „Erinnerungen an Training und Supplements zu Uhrzeiten, die der Nutzer selbst einstellt.“

## 3. Store-Eintrag

**Wachstum › Store-Präsenz › Haupteintrag im Store.** Texte und Grafiken stehen in [`store-eintrag.md`](store-eintrag.md) und im Ordner [`grafiken/`](grafiken/).

Zum Hochladen am Handy: Die Bilder auf GitHub öffnen, lange antippen und speichern. Danach kannst du sie in der Play Console aus der Galerie auswählen.

Unter **Store-Einstellungen** außerdem die Kategorie **Gesundheit & Fitness** und eine Kontakt-E-Mail-Adresse eintragen.

**Länder:** Die App ist nur auf Deutsch, daher reichen **Deutschland, Österreich und die Schweiz** (bei jedem Test- bzw. Produktions-Track unter „Länder/Regionen“).

## 4. App-Bundle bereitstellen

Google Play nimmt keine APK, sondern ein **App-Bundle (`RueckenPlan.aab`)**. Das baut GitHub automatisch:

1. Die Änderungen auf den Standard-Branch übernehmen (das erledigt Claude, wenn du zustimmst). GitHub baut und testet dann und veröffentlicht **Version 1.2.0** unter „Releases“.
2. Auf https://github.com/moster803/FitPlan/releases/latest unter **Assets** die Datei `RueckenPlan.aab` herunterladen.

## 5. Geschlossener Test (12 Tester, 14 Tage)

**Testen und veröffentlichen › Testen › Geschlossene Tests › Track „Closed testing – Alpha“ verwalten**

1. **Tester:** „E-Mail-Liste erstellen“, z. B. „Familie & Freunde“, und die **Google-Konto-Adressen** (Gmail) von mindestens 12 Personen eintragen. Besser 15, falls jemand abspringt.
2. **Länder/Regionen:** Deutschland, Österreich, Schweiz.
3. **Neuen Release erstellen:**
   - Bei **App-Signatur** die Empfehlung übernehmen: **„Von Google generierten App-Signaturschlüssel verwenden“** (Play App Signing). Der Schlüssel, mit dem GitHub das Bundle signiert, wird dabei automatisch zu deinem **Upload-Schlüssel**.
   - `RueckenPlan.aab` hochladen.
   - Release-Name: `1.2.0`
   - Versionshinweise:
     ```
     <de-DE>
     Erste Version von RückenPlan im Play Store: tägliche Rückenübungen mit Anleitung, geführtem Training und Erinnerungen, dazu ein Planer für Supplements.
     </de-DE>
     ```
   - „Weiter“ › „Speichern und veröffentlichen“. Google prüft die App (meist wenige Stunden bis Tage).
4. Ist der Test freigegeben, unter **Tester** den **Link zur Teilnahme** kopieren und an alle Tester schicken. Jeder Tester öffnet den Link, tippt auf **„Tester werden“** und installiert RückenPlan über den Play Store.
5. **14 Tage warten.** Alle 12+ Tester müssen die ganze Zeit angemeldet bleiben und sollten die App ab und zu öffnen. Google achtet auch darauf, ob die App wirklich benutzt wird.

**Tipp:** Wer keine 12 Leute findet: Es gibt Communities, in denen sich Entwickler gegenseitig testen. Echte Bekannte, die die App wirklich ausprobieren, sind aber besser, weil Google nach Rückmeldungen fragt.

## 6. Zugriff auf die Produktion beantragen

Nach 14 Tagen erscheint im **Dashboard** der Knopf **„Zugriff auf Produktion beantragen“**. Google fragt unter anderem:

- **Wie hast du Tester gefunden?** z. B. „Familie, Freunde und Kollegen, die Rückenübungen machen.“
- **Wie viel Feedback gab es und was wurde geändert?** Ehrlich antworten. Konkrete Beispiele helfen, etwa „Erinnerungen kamen auf Samsung zu spät, Hinweis zur Akku-Optimierung ergänzt“. Feedback deiner Tester kann Claude vor dem Antrag in die App einbauen.
- **Ist die App bereit?** Kurz beschreiben, was die App kann und für wen sie gedacht ist.

## 7. Veröffentlichen

Nach der Freigabe: **Testen und veröffentlichen › Produktion › „Neuen Release erstellen“** und dasselbe Bundle aus der Mediathek wählen (oder den Release aus dem geschlossenen Test übertragen). Speichern, zur Überprüfung senden, fertig. Nach der Prüfung ist RückenPlan im Play Store.

## Wichtig: Wechsel von der GitHub-Version zur Play-Version

Google signiert die App im Play Store mit einem eigenen Schlüssel. Deshalb kann die Play-Store-Version **nicht über eine von GitHub installierte Version** installiert werden (und umgekehrt). Auf deinem eigenen Handy einmalig:

1. In RückenPlan **Einstellungen › „Backup speichern“**.
2. RückenPlan deinstallieren.
3. RückenPlan aus dem Play Store installieren (während des Tests über den Tester-Link).
4. Die Einrichtung kurz durchtippen, dann **Einstellungen › „Backup wiederherstellen“**.

Danach kommen alle Updates automatisch über den Play Store.

## Updates später

1. Claude erhöht `versionCode` und `versionName` in `app/build.gradle.kts` und schreibt `.github/release-notes.md`.
2. Auf dem Standard-Branch baut GitHub automatisch ein neues Release mit `RueckenPlan.aab`.
3. In der Play Console unter **Produktion › Neuen Release erstellen** das neue Bundle hochladen.

Die Datei `app/signing/fitplan-release.p12` und das Secret `FITPLAN_KEYSTORE_PASSWORD` sind jetzt dein **Upload-Schlüssel**. Geht er verloren, kann Google ihn zurücksetzen (Play Console › App-Integrität). Gut aufheben solltest du ihn trotzdem.

## Gut zu wissen

- Die **Paket-ID** `de.fitplan.app` steht in der Play-Store-Adresse der App und lässt sich nach dem ersten Upload nicht mehr ändern. Für Nutzer ist sie sonst nicht sichtbar.
- Mit einem privaten Konto zeigt Google Play deinen **Namen** und dein **Land** als Entwickler an, dazu die Kontakt-E-Mail-Adresse.
- Google verlangt, dass die App jedes Jahr auf eine aktuelle Android-Version zielt (`targetSdk`). RückenPlan nutzt Android 16 (API 36) und ist damit aktuell.
