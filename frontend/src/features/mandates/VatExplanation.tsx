/**
 * Explanation of the field "Optierend" with focus on farmers (008 FR-002, research R1 to R3).
 *
 * Shown folded below the field in the creation and the edit form. The legal state is the one of
 * December 2026; the flat rate of § 24 Abs. 1 UStG is left out on purpose because it changes
 * by ordinance (research R1).
 */

/**
 * The folded explanation.
 *
 * @returns the explanation
 */
export function VatExplanation(): React.JSX.Element {
  return (
    <details className="vat-explanation">
      <summary>Was bedeutet „optierend“?</summary>
      <p>
        <strong>Optierend</strong> heißt: Das Mitglied ist zum Vorsteuerabzug berechtigt. Die
        Umsatzsteuer, die es nach einem Schaden für Wiederbeschaffung oder Reparatur zahlt, bekommt
        es vom Finanzamt zurück. Die Versicherung ersetzt sie dann nicht, und die
        Versicherungssummen gelten ohne Umsatzsteuer (netto).
      </p>
      <h3>Landwirte</h3>
      <ul>
        <li>
          Die meisten Landwirte versteuern nach Durchschnittssätzen („pauschalierend“, § 24 Abs. 1
          UStG). Damit ist die Vorsteuer pauschal abgegolten; Umsatzsteuer auf Einkäufe bekommen sie
          nicht zurück. Ihre Summen gelten mit Umsatzsteuer (brutto): „Optierend“ = Nein.
        </li>
        <li>
          Ein Landwirt kann beim Finanzamt auf die Pauschalierung verzichten und zur
          Regelbesteuerung wechseln („optieren“, § 24 Abs. 4 UStG). Die Erklärung muss bis zum 10.
          Januar beim Finanzamt sein, gilt ab Beginn des Vorjahres und bindet mindestens fünf
          Kalenderjahre. Danach zieht er Vorsteuer ab: „Optierend“ = Ja.
        </li>
        <li>
          Lag der Gesamtumsatz im Vorjahr über 600.000 Euro, ist die Pauschalierung nicht erlaubt;
          der Betrieb ist regelbesteuert: „Optierend“ = Ja.
        </li>
      </ul>
      <h3>Andere Mitglieder</h3>
      <p>
        Gewerbebetriebe mit Regelbesteuerung ziehen ebenfalls Vorsteuer ab (Ja). Kleinunternehmer (§
        19 UStG) und Privatpersonen nicht (Nein).
      </p>
      <h3>Folgen für die Versicherungssummen</h3>
      <ul>
        <li>Bei „Ja“ alle Summen außer Häuslichem Inventar ohne Umsatzsteuer eintragen.</li>
        <li>
          Häusliches Inventar bleibt immer mit Umsatzsteuer: Hausrat ist privat, dafür gibt es
          keinen Vorsteuerabzug.
        </li>
        <li>
          Bleiben die Summen trotz Vorsteuerabzug brutto, zahlt das Mitglied Beitrag für
          Umsatzsteuer, die im Schadenfall nicht ersetzt wird. Stehen die Summen netto, obwohl das
          Mitglied pauschaliert, ist es unterversichert.
        </li>
        <li>
          Wird ein bestehendes Mandat auf „Ja“ umgestellt, zeigt VERA eine Vorschau der
          umgerechneten Summen, die Sie übernehmen und drucken können.
        </li>
      </ul>
      <h3>Wichtig</h3>
      <p>
        Ob das Mitglied optiert hat, weiß das Mitglied oder sein Steuerberater. Fragen Sie nach:
        „Ziehen Sie Vorsteuer ab?“ VERA gibt keine Steuerberatung. Maßgeblich sind die
        Versicherungsbedingungen und die Satzung der Brandversicherung.
      </p>
      <p className="hint">
        Rechtsgrundlagen: § 24 Abs. 1 und 4, § 19, § 12 UStG; Umsatzsteuer im Versicherungswert nach
        den Musterbedingungen der Feuerversicherung (AFB 2010 § 7 Nr. 3, § 8 Nr. 8). Stand: Dezember
        2026.
      </p>
    </details>
  );
}
