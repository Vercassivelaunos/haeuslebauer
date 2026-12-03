# Häuslebauer

Android-App zur Planung der Finanzierung eines Hauskaufs in Baden-Württemberg: Zielsparsumme, Förderfenster (KfW, L-Bank), Tragfähigkeit und Plan/Ist-Vergleich der Ersparnisse.

- Konzept: [docs/konzept.md](docs/konzept.md)
- Recherche mit Quellen: [docs/recherche/](docs/recherche/)
- Referenzdaten (Zinsen, Pauschalen, Förderregeln, jeweils mit Quelle und Stand): [data/referenz.json](data/referenz.json)

## Aufbau

| Modul | Inhalt |
|---|---|
| `core` | Rechenkern in reinem Kotlin, ohne Android-Abhängigkeit |
| `app` | Android-App (folgt in Etappe 2) |

Wichtige Klassen im Rechenkern (`core/src/main/kotlin/de/haeuslebauer/core/`):

- `referenz/Referenz.kt` – lädt `data/referenz.json`
- `modell/Modell.kt` – Eingaben: Haushalt, Einkommensphasen, Objekte, Konten, Annahmen
- `rechnen/Foerderpruefung.kt` – Zulässigkeit von KfW 300/308/297/124 und L-Bank Z15/Z20/Wohnen mit Kind, mit Begründung je Prüfpunkt
- `rechnen/Finanzierung.kt` – Aufbau der Darlehen, Bankzins nach Beleihungsauslauf
- `rechnen/Tragfaehigkeit.kt` – Haushaltsrechnung der Banken (drei Varianten) und L-Bank-Belastungstabelle
- `rechnen/Planer.kt` – kleinstes nötiges Eigenkapital je Förderkombination, Zeitstrahl, Umkehrrechnung
- `rechnen/Sparen.kt` – Sparprognose (inkl. Abgeltungsteuer auf Depotgewinne) und Plan/Ist-Vergleich

## Tests

```
./gradlew :core:test
```
