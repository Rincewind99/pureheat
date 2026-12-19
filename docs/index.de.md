---
title: PureHeat – sieh, was deine Fußbodenheizung wirklich macht
description: >-
  Kostenlose Open-Source-App für Android und Fußbodenheizung mit Homematic IP. Zeigt, welcher
  Heizkreis heizt und wie weit jedes Ventil offen ist, erkennt offene Fenster und lernt jeden Raum.
image: https://cplagens.github.io/pureheat/store/feature-graphic-de.jpg
lang: de
---

<p align="center"><img src="assets/logo.svg" width="112" height="112" alt="PureHeat-Logo"></p>

[English](./) · **Deutsch**

**PureHeat** ist eine kostenlose Android-App für **Fußbodenheizung mit Homematic IP**. Die offizielle
App zeigt Soll- und Ist-Temperatur – PureHeat zeigt, was am Heizkreisverteiler passiert: welcher
Heizkreis gerade heizt, wie weit jedes Ventil offen ist und wie lange ein Raum zum Aufheizen braucht.

| ![Übersicht mit Ventilöffnung je Heizkreis](screenshots/dashboard.png) | ![Raumdetail mit Temperatur und Ventil](screenshots/room-detail.png) | ![Gelerntes Raummodell und Probefahrt](screenshots/room-model.png) | ![Wochen-Heizprofil](screenshots/heating-profile.png) |
|:-:|:-:|:-:|:-:|
| Welcher Heizkreis heizt | Erkanntes offenes Fenster | Gelerntes Raummodell | Heizprofile |

## Was die App kann

- **Heizkreise auf einen Blick:** Ventilöffnung je Heizkreis, Warnung, wenn ein Ventil offen bleibt,
  der Raum aber nicht wärmer wird (z. B. hängender Ventilstift), Störungen mit wahrscheinlicher Ursache.
- **Verlauf** bis zu 2 Jahre, im Hintergrund aufgezeichnet, akkuschonend.
- **Lernendes Raummodell:** Wärmeverlust, Heizleistung, Totzeit des Estrichs und Sonneneintrag je
  Raum – „wie lange von 19 auf 22 °C?“ Eine tägliche **Probefahrt** zeigt, wie gut die Vorhersagen treffen.
- **Offene Fenster und Duschen** erkannt aus Temperatur und Luftfeuchte.
- **Heizprofile:** bearbeiten, aktivieren, rückgängig machen, Komfortzeiten-Planer – immer mit
  Änderungsliste und Bestätigung. Ansonsten liest die App nur.
- 12 Sprachen, ausführliche Hilfe in der App, **Demo-Modus** mit erfundenen Daten, falls du keine Anlage hast.

## Verbindung

Entweder die **Homematic IP Cloud** (Access Point HmIP-HAP) oder dein eigenes **Home Assistant** mit
der Integration Homematic(IP) Local (CCU/OpenCCU) – lokal, nur https. Dazu ein
Fußbodenheizungsaktor (z. B. HmIP-FAL) mit Wandthermostaten und Android 8.0 oder neuer.

## Datenschutz

Kein Konto, keine Werbung, kein Tracking. Messwerte und Einstellungen bleiben auf deinem Telefon.
Details: [Datenschutzerklärung](privacy.html).

## So bekommst du die App

PureHeat ist in der **Beta bei Google Play**: tritt der Google Group
[pureheat-test](https://groups.google.com/g/pureheat-test) bei und melde dich dann bei
[Google Play](https://play.google.com/apps/testing/de.cplagens.pureheat) mit demselben Konto als
Tester an. Quellcode, Fehler und Ideen: [github.com/cplagens/pureheat](https://github.com/cplagens/pureheat)
(Apache 2.0).

<sub>PureHeat ist ein unabhängiges Projekt und nicht mit eQ-3 verbunden. Homematic IP ist eine Marke
der eQ-3 AG. Screenshots aus dem Demo-Modus.</sub>
