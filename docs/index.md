---
title: PureHeat – see what your floor heating is really doing
description: >-
  Free, open-source Android app for Homematic IP floor heating. Shows which circuit is heating and
  how far each valve is open, detects open windows and learns how each room heats up.
image: https://cplagens.github.io/pureheat/store/feature-graphic-en.jpg
lang: en
---

<p align="center"><img src="assets/logo.svg" width="112" height="112" alt="PureHeat logo"></p>

**English** · [Deutsch](index.de.html)

**PureHeat** is a free Android app for **floor heating with Homematic IP**. The official app shows
target and current temperature – PureHeat shows what happens at the heating manifold: which circuit
is heating right now, how far each valve is open, and how long a room takes to warm up.

| ![Overview with valve opening per circuit](screenshots/dashboard.png) | ![Room detail with temperature and valve](screenshots/room-detail.png) | ![Learned room model and probe run](screenshots/room-model.png) | ![Weekly heating profile](screenshots/heating-profile.png) |
|:-:|:-:|:-:|:-:|
| Which circuit is heating | Detected open window | Learned room model | Heating profiles |

## What it does

- **Heating circuits at a glance:** valve opening per circuit, warning when a valve stays open but
  the room doesn't get warmer (e.g. a stuck valve pin), faults with likely causes.
- **History** for up to 2 years, recorded in the background, battery-friendly.
- **Learning room model:** heat loss, heating power, screed dead time and sun gain per room –
  "how long from 19 to 22 °C?" A daily **probe run** shows how well the predictions hit.
- **Open windows and showers** detected from temperature and humidity.
- **Heating profiles:** edit, activate, undo, comfort-time planner – always with a list of changes
  and a confirmation. Otherwise the app only reads.
- 12 languages, detailed help in the app, a **demo mode** with invented data if you have no system.

## How it connects

Either the **Homematic IP Cloud** (access point HmIP-HAP) or your own **Home Assistant** with the
Homematic(IP) Local integration (CCU/OpenCCU) – local, https only. Needs a floor heating actuator
(e.g. HmIP-FAL) with wall thermostats and Android 8.0 or newer.

## Privacy

No account, no ads, no tracking. Measurements and settings stay on your phone. Details:
[privacy policy](privacy.html).

## Get it

PureHeat is in **beta on Google Play**: join the Google Group
[pureheat-test](https://groups.google.com/g/pureheat-test), then opt in on
[Google Play](https://play.google.com/apps/testing/de.cplagens.pureheat) with the same account.
Source code, issues and ideas: [github.com/cplagens/pureheat](https://github.com/cplagens/pureheat)
(Apache 2.0).

<sub>PureHeat is an independent project and not affiliated with eQ-3. Homematic IP is a trademark
of eQ-3 AG. Screenshots from the demo mode.</sub>
