# ADR 0019: Abschreibung der Einzelstücke berechnet, nicht gespeichert

**Status**: Angenommen (2026-12-21, mit der Umsetzung von Feature 019-einzelstuecke-abschreibung;
Grundlage research R3, R4, R5, Issue #92).

## Kontext

Einzelstücke im Toten Inventar mit einem Betrag über der Wertgrenze werden in 2c jährlich
abgeschrieben, wenn sie überwiegend außerhalb des Betriebs eingesetzt werden, zu einer
fremdarbeitenden Bruchteilsgemeinschaft gehören oder der Betrieb gewerblich ist. Die frei
werdenden Beträge gehen in die Vorsorgeversicherung, die Gesamtsumme bleibt gleich. Der
Versicherungsschein bleibt unverändert: Die Abschreibung erzeugt weder eine neue Version (#54)
noch einen Eintrag im Änderungsprotokoll (Jochen 2026-12-18). Alle Grenzwerte und Sätze sollen
in den Einstellungen gepflegt werden (Jochen 2026-12-19).

## Entscheidung

- **Berechnet bei jedem Lesen, nie gespeichert**: `DepreciationPlan` rechnet aus Betrag, „Erste
  Abschreibung zum“ und den Regeln die Zeilen je 1. Januar (Abschreibung HALF_UP auf Cent,
  Kappung an der Untergrenze). `MandateDepreciation` sammelt die Pläne eines Mandats und die Werte
  von 2c und Vorsorge zum heutigen Tag (Europe/Berlin); die Mandatsantwort trägt sie als
  `depreciation`. Gespeicherte Summen, Gesamtsumme, Version und Änderungsprotokoll bleiben
  unberührt.
- **Regeln mit Zeiträumen im Modul `organisation`**: Wertgrenze, Anteil außerhalb, Satz und
  Untergrenze pflegt der Administrator wie die Umsatzsteuersätze (erneute Anmeldung, Version,
  Verlauf `SINGLE_ITEM_RULES`, Sicherheitsereignis). Die Zeiträume beginnen am 01.01.1900, folgen
  lückenlos aufeinander und enden offen. `mandate` liest sie über die veröffentlichte Schnittstelle
  `SingleItemRules`.
- **Feste Fassung je Plan**: Ein Plan nutzt die Fassung, die zum Datum seiner ersten Abschreibung
  gilt (019 FR-011). Eine Änderung der Regeln verschiebt laufende Pläne nicht.
- **Kein Stichtagslauf**: Es gibt keinen Job, der zum 1. Januar etwas schreibt.

## Folgen

- Fällt eine Bedingung weg, wird der Gegenstand entfernt oder aus 2c verschoben, entfällt der
  Plan ganz, auch für vergangene Stichtage (019 FR-019); es gibt keinen gespeicherten Zwischenstand.
- Export (005) und Beitragseinzug (009) arbeiten mit den erfassten Werten; der Export enthält die
  Einzelstück-Angaben, aber keinen Plan (019 FR-016). Auswertungen, Einhebegebühr und das
  Abschreibungsdokument übernehmen die Werte zum Stichtag in ihren eigenen Features (#84, #88,
  #91, #54, #70, #71).
- Mit der Versionierung (#54) kann die „Erste Abschreibung zum“ an den Beginn einer Version
  gebunden werden; bis dahin ist sie vorbelegt mit dem 01.01. nach „gültig ab“ und änderbar.
