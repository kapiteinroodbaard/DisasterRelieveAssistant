## MODIFIED Requirements

### Requirement: Markering bijwerken en verwijderen
Leden SHALL de vrije tekst van een markering kunnen aanvullen; de auteur en coordinators SHALL een markering kunnen verwijderen. Na verwijderen SHALL een melding met "Ongedaan maken" verschijnen; wie ongedaan maakt, SHALL de markering ongewijzigd terugzien.

#### Scenario: Weg weer open
- **WHEN** de auteur een markering "weg afgesloten" verwijdert omdat de weg weer open is
- **THEN** verdwijnt de markering na synchronisatie bij alle leden

#### Scenario: Verkeerde markering verwijderd
- **WHEN** een coordinator per ongeluk de markering "Brug Molenweg" verwijdert en op "Ongedaan maken" tikt
- **THEN** staat "Brug Molenweg" met dezelfde tekst en foto weer op de kaart
