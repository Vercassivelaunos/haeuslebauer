# Häuslebauer – Konzept

Stand: 03.12.2026 · Status: Entwurf zur Freigabe

## 1. Ziel und Abgrenzung

Die App beantwortet für einen Haushalt in Baden-Württemberg, der Wohneigentum plant:

1. **Wie viel Eigenkapital müssen wir für ein Objekt um X € ansparen?** (Startansicht)
2. **Was können wir uns wann leisten?** (Umkehrrechnung)
3. **Liegen wir mit dem Sparen im Plan?** (Plan/Ist-Vergleich)

Die Zielsparsumme ist **Ergebnis**, keine Eingabe. Sie hängt vom Kaufzeitpunkt ab, weil Förderberechtigung, Einkommen und Ersparnis sich mit der Zeit ändern.

**Nicht in Version 1:** Planung von Kreditabrufen und Bauabschnitten, Zahlungsverfolgung, automatische Bankanbindung, iOS.

## 2. Nutzer und Plattform

- Zwei Nutzer (Paar), beide Android. Verteilung als APK, kein Play Store.
- Gemeinsamer Datenbestand auf beiden Handys, offline nutzbar, automatischer Abgleich.
- Zugang über ein gemeinsames Passwort, kein Benutzerkonto. Entsperren danach per Fingerabdruck.

## 3. Kernidee: Zeitstrahl der Kaufzeitpunkte

Für jeden möglichen Kaufmonat (z. B. die nächsten 5 Jahre) berechnet die App:

| Größe | Bedeutung |
|---|---|
| Erreichbare Förderung | Welche Programme sind zu diesem Zeitpunkt zulässig (Einkommensgrenzen, Kinderalter, Fristen)? |
| Nötiges Eigenkapital | Kleinstes Eigenkapital, mit dem Finanzierung, Tragfähigkeit und Programmvorgaben aufgehen |
| Prognostizierte Ersparnis | Summe aller Konten zum Monat, nach Steuern auf Depotgewinne |
| Ergebnis | machbar / knapp / nicht machbar, plus Differenz in € |

Daraus ergeben sich der **früheste machbare Kaufmonat** und die **Zielsparsumme** für einen gewählten Monat. Förderfenster (z. B. „Z15 nur, solange Rückkehr in den Beruf > 12 Monate nach Antrag“) werden auf dem Zeitstrahl markiert.

**Mehrere Objekte:** Der Zeitstrahl zeigt wahlweise ein Objekt (Umschalten zwischen Objekten) oder mehrere Objekte gleichzeitig. Beides ist eine Einstellung in der Ansicht.

## 4. Bildschirme

1. **Einrichtung** (einmalig, später änderbar)
   - Haushalt: Kinder mit Geburtsdatum, vorhandenes Wohneigentum (ja/nein)
   - Einkommen als Zeitachse je Person: Besoldungsgruppe und Erfahrungsstufe oder Bruttobetrag, Beginn/Ende von Phasen (Elternzeit, Teilzeit, Rückkehr), Stufenaufstiege
   - Zu versteuerndes Einkommen aus den Steuerbescheiden (je Jahr; fehlende Jahre als Schätzung markiert)
   - PKV-Beiträge, Fahrzeuge, sonstige Kreditraten
   - Bausparvertrag: Bausparsumme, Guthaben, Darlehenszins, Tilgungsbeitrag
   - Konten: 2 Depots, 2 Tagesgeld, Bausparkonto, mit Anfangsstand
2. **Übersicht**: Zielsparsumme, aktueller Stand, Fortschritt, frühester machbarer Kaufmonat, Warnungen (veraltete Referenzdaten, Förderfenster schließt bald)
3. **Zeitstrahl** (siehe Abschnitt 3)
4. **Objekt-Szenarien**: Kaufpreis bzw. Preisspanne, Neubau/Bestand, Energiestandard bzw. -klasse, Wohnfläche, Makler ja/nein, Sanierungskosten (Bestand). Mehrere Szenarien speicherbar.
5. **Finanzierung im Detail**: Darlehensbausteine mit Betrag, Zins, Tilgung, Zinsbindung; Monatsrate über die Zeit; Restschuld am Ende jeder Zinsbindung; Belastung im Verhältnis zur tragbaren Rate
6. **Szenario-Vergleich**: Zinsniveau, Anschlusszins, Kaufpreis, Einkommensänderungen, Rendite des Ersparten, nebeneinander oder als Bandbreite
7. **Kontostände**: Eingabe neuer Stände (jederzeit, ohne festen Rhythmus), Verlauf Plan gegen Ist als Diagramm
8. **Referenzdaten**: alle recherchierten Werte mit Quelle, Link, Stand-Datum und Altersanzeige
9. **Einstellungen**: Bank-Variante der Haushaltsrechnung, Renditeannahmen, Backup, Passwort

## 5. Rechenmodell

### 5.1 Gesamtkosten

Kaufpreis + Grunderwerbsteuer (5 %) + Notar/Grundbuch (Standard 2 %) + Makler (Standard 3,57 %, abschaltbar) + Sanierung bzw. Baunebenkosten.

### 5.2 Förderprüfung je Kaufmonat

| Programm | Prüfung |
|---|---|
| L-Bank Z15 / Z20 | Kind < 18; Einkommen (Brutto − Werbungskosten, inkl. Zulagen) der 12 Monate ab Antrag ≤ Grenze, **bekannte Änderungen in diesem Zeitraum zählen für volle 12 Monate**; Eigenkapital ≥ 15 % bzw. 25 %, davon ≥ 8,5 % echt; Wohnfläche 90–160 m² (4 Personen); Vermögen ≤ 50 % der Gesamtkosten; Tragfähigkeit nach L-Bank-Belastungstabelle |
| KfW 300 (Neubau) | Kind < 18 am Antragstag; kein Wohneigentum; Ø zu versteuerndes Einkommen des 2. und 3. Jahres vor Antrag ≤ 90.000 € + 10.000 € je weiteres Kind; Objekt EH40 mit Lebenszyklusanforderung |
| KfW 308 (Bestand) | wie 300; Objekt Energieklasse F/G/H; Sanierungspflicht → Sanierungskosten werden eingeplant |
| KfW 297 | Neubau EH40, keine Einkommensgrenze; nicht mit 300 |
| KfW 124 | immer zulässig |
| L-Bank „Wohnen mit Kind“ | Summe positiver Einkünfte ≤ 200.000 € |

Jede Prüfung zeigt ihr Ergebnis mit Begründung („Ø zvE 2025/2026 = 97.400 € ≤ 100.000 €“). Regeln, deren Auslegung unsicher ist, werden als „mit Förderstelle klären“ markiert.

### 5.3 Finanzierungsaufbau

Reihenfolge: Förderdarlehen bis zum jeweiligen Höchstbetrag (günstigstes zuerst, Kombinationsverbote beachten) → Bausparvertrag (Guthaben als Eigenkapital, wahlweise Bauspardarlehen) → Bankdarlehen für den Rest.

Antragsvorlauf: 3 Monate allgemein, bei L-Bank Z15/Z20 12 Monate (L-Bank: derzeit mindestens ein Jahr bis zur Bewilligung). Liegt der nötige Antragsmonat in der Vergangenheit, ist das Programm für diesen Kaufmonat nicht mehr erreichbar.

Rang im Grundbuch (Recherche 05.12.2026): Mit Z15/Z20 rechnet die App drei Rangfolgen als eigene Varianten. (1) L-Bank erstrangig, Bank nachrangig: 15 % Eigenkapital, Zinsaufschlag auf das Bankdarlehen (Annahme, Standard 0,6 PP; Quellen 0,3–0,9 PP). (2) L-Bank erstrangig mit Ergänzungsfinanzierung der L-Bank statt Bank. (3) Bank erstrangig, L-Bank nachrangig: 25 % Eigenkapital, kein Aufschlag. Der Bankzins richtet sich nach dem Beleihungsauslauf aus Sicht der Bank (eigenes Darlehen, KfW über die Hausbank, L-Bank nur wenn vorrangig).

Der Zins des Bankdarlehens hängt vom Beleihungsauslauf ab (Zinstabelle nach Beleihung und Zinsbindung aus den Referenzdaten).

### 5.4 Tragfähigkeit

Drei Bank-Varianten wählbar, Standard ist „vorsichtig“:

| Variante | Lebenshaltung 2 Erw. + 2 Kinder | Grundlage |
|---|---|---|
| Vermittler | ca. 1.500 € | Interhyp, Dr. Klein |
| Vorsichtig | ca. 2.100 € | Servicehypo |
| Einkommensabhängig | 2.000–4.000 € | Frankfurter Volksbank |

Hinzu kommen Bewirtschaftung je m², PKV, Kfz-Pauschale und sonstige Raten. Kindergeld wird als Einnahme angesetzt. Ergebnis ist der frei verfügbare Überschuss; die Rate darf ihn nicht übersteigen, mit 10 % Reserve.

Wenn Z15 im Spiel ist, wird zusätzlich die L-Bank-Belastungstabelle geprüft (Beamtenbrutto × 1,15, Bewirtschaftung 47–64 €/m²/Jahr, Kredite mit < 8 J. Bindung fiktiv 7 %).

### 5.5 Nötiges Eigenkapital

Für jede zulässige Förderkombination (z. B. ohne Förderung, nur Z15, KfW 308 + Z15) sucht die App das kleinste Eigenkapital, bei dem alle Bedingungen erfüllt sind (Tragfähigkeit, Mindesteigenkapital der Programme, Kaufnebenkosten aus Eigenkapital, maximale Beleihung). Weil der Zins vom Beleihungsauslauf und damit vom Eigenkapital abhängt, wird schrittweise gesucht statt geschlossen gerechnet.

**Unterdeckung bis zur Rückkehr in den Beruf:** Ist die Rate vor einer bekannten Einkommenssteigerung (z. B. Ende der Elternzeit) nicht tragbar, wird die Summe der Fehlbeträge als zusätzliche Rücklage zum Eigenkapitalbedarf addiert. Das gilt bis zur letzten bekannten Einkommensänderung, höchstens 48 Monate. Danach muss die Rate in jedem Monat des Prüfzeitraums (10 Jahre) tragbar sein.

**Welche Kombination ist „die beste“?** Förderung senkt nicht unbedingt das nötige Eigenkapital (Z15 verlangt mindestens 15 %), aber oft die Zinskosten erheblich. Jede Variante zeigt deshalb Eigenkapitalbedarf **und** Zinskosten der ersten 10 Jahre. Der Kaufmonat ist der früheste, in dem das Ersparte für irgendeine Kombination reicht; der Kauf wird nie verschoben, nur um Zinsen zu sparen. Unter den dann bezahlbaren Kombinationen wählt die App nach geringsten Zinskosten (Standard) oder kleinstem Eigenkapital. Jede Variante nennt den Engpass, der weniger Eigenkapital verhindert. Varianten mit fehlenden Angaben (z. B. Steuerbescheid) werden als „unter Vorbehalt“ markiert.

### 5.6 Sparprognose

- Je Konto: aktueller Stand + Sparrate + Rendite (Tagesgeld: Zinsannahme; Depot: vorsichtige Renditeannahme).
- Depots: Einstandswert wird erfasst; nutzbar ist der Stand nach Abgeltungsteuer auf den Gewinn (Teilfreistellung für Aktienfonds, Sparerpauschbetrag).
- Warnung, wenn der Kauf näher rückt und noch ein großer Anteil im Depot liegt.

### 5.7 Szenarien

Jede Unsicherheit ist ein Parameter mit Basiswert und Bandbreite: Zinsniveau beim Abschluss, Anschlusszins nach der Zinsbindung, Kaufpreis bzw. Baukosten, Einkommensverlauf, Rendite. Für den Anschlusszins prüft die App, ob die Rate mit der Restschuld bei z. B. 6 % noch tragbar wäre.

## 6. Daten

### 6.1 Nutzerdaten (verschlüsselt in der Cloud)

Haushalt, Einkommenszeitachsen, Steuerbescheid-Werte, Ausgaben, Bausparvertrag, Konten mit Ständen (Datum, Betrag, bei Depots Einstandswert), Objekt-Szenarien, Einstellungen.

### 6.2 Referenzdaten (in der App eingebaut)

Eine versionierte Datei im Repo (`data/referenz.json`) mit Bauzinsen nach Beleihung und Zinsbindung, Haushaltspauschalen, Kaufnebenkosten, Förderprogrammen (Regeln, Höchstbeträge, Zinsen), Besoldungstabellen, Kindergeld. **Jeder Wert trägt Quelle, Link und Stand-Datum.** Die App zeigt das Alter an und warnt, wenn Zinsdaten älter als 2 Monate sind.

Grundlage ist `docs/recherche/2026-12-03_recherche.md`.

**Aktualisierung nur auf Anweisung:** Ich recherchiere neu → Pull Request mit geänderter `referenz.json` und Änderungsliste → Prüfung und Merge → automatischer APK-Bau.

## 7. Technik

| Bereich | Entscheidung |
|---|---|
| App | Android nativ, Kotlin + Jetpack Compose |
| Rechenkern | Eigenes Modul ohne Android-Abhängigkeit, vollständig durch Tests abgedeckt (inkl. Nachrechnung der Beispiele aus KfW-/L-Bank-Unterlagen) |
| Speicher | Firebase Firestore, Gratis-Tarif; eingebaute Offline-Synchronisation |
| Verschlüsselung | Schlüssel aus dem gemeinsamen Passwort abgeleitet (Argon2id oder PBKDF2), Daten mit AES-GCM verschlüsselt, bevor sie das Handy verlassen. Firebase sieht nur Chiffretext. |
| Anmeldung | Firebase anonyme Anmeldung im Hintergrund; Speicherort wird aus dem Passwort abgeleitet; Sicherheitsregeln beschränken den Zugriff. Entsperren auf dem Gerät per Fingerabdruck. |
| Backup | Export der verschlüsselten Daten als Datei nach Google Drive, manuell und optional wöchentlich automatisch |
| Build | GitHub Actions baut bei jedem Merge eine signierte APK und legt sie als Release im privaten Repo ab |

**Wichtig:** Geht das Passwort verloren, sind die Daten nicht wiederherstellbar, auch nicht aus dem Backup.

**Einmalige Einrichtung durch den Nutzer** (mit Anleitung): Firebase-Projekt anlegen, Konfigurationsdatei und Signaturschlüssel als GitHub-Secrets hinterlegen.

## 8. Umsetzung in Etappen

1. **Rechenkern** (erledigt): Gesamtkosten, Förderprüfung, Finanzierungsaufbau, Tragfähigkeit, Eigenkapitalsuche, Sparprognose; Referenzdaten-Datei; Tests
2. **App-Grundgerüst** (erledigt): Haushalt, Objekte, Konten, Annahmen mit Quellen, Übersicht mit Zielsparsumme und Förderprüfung, lokale Speicherung
3. **Zeitstrahl und Finanzierungsdetail** (erledigt): Diagramm Erspartes gegen „mindestens nötig“ für ein bis drei Objekte, Kosten des Wartens (Miete bis Kauf plus Zinsen), Preissteigerung als Annahme, Detailansicht mit Darlehen, Tragfähigkeitsdiagramm und Tilgungsplan
4. **Kontostände, Plan/Ist-Diagramm**
5. **Firestore-Synchronisation mit Verschlüsselung, Backup**
6. **Szenario-Vergleich, Umkehrrechnung „Was können wir uns leisten?“**
7. **APK-Build über GitHub Actions**

## 9. Offene Punkte

Fachlich (außerhalb der App zu klären, Ergebnis fließt in die Referenzdaten):

1. Z15: Wie legt die Wohnraumförderungsstelle eine geplante, noch nicht vereinbarte Rückkehr in den Beruf aus?
2. KfW 300/308: Gilt das zvE laut Bescheid auch, wenn keine Kinderfreibeträge angesetzt wurden?
3. Beihilfe: Erhalten beide beihilfeberechtigten Eltern 70 %? (wirkt auf PKV-Beiträge)
4. HeimVorteil BW: Start und Ausgestaltung.

Technisch (beim Bau zu prüfen):

5. Automatisches Backup nach Google Drive über die Android-Dateiauswahl im Hintergrund zuverlässig möglich?
