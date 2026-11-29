## ADDED Requirements

### Requirement: Gemeenschap verlaten
Elk lid, ook de enige coordinator, SHALL de gemeenschap kunnen verlaten na een bevestiging die zegt dat alles van dit toestel verdwijnt en dat dit niet ongedaan kan worden gemaakt. Verlaten SHALL alle gegevens van de app op dit toestel wissen (gebeurtenissen, locaties, sleutels en identiteit, foto's, offline kaarten, instellingen) en het delen met anderen stoppen; daarna SHALL de app beginnen bij het eerste scherm. Verlaten SHALL niets aan andere telefoons melden.

#### Scenario: Hulpverlener verlaat de gemeenschap
- **WHEN** Wim in Instellingen "Gemeenschap verlaten" kiest en bevestigt
- **THEN** stopt zijn telefoon met delen, zijn alle gegevens van de app op zijn telefoon weg en toont de app het eerste scherm om een gemeenschap te maken of toe te treden

#### Scenario: Anderen houden hun gegevens
- **WHEN** Wim de gemeenschap verlaten heeft
- **THEN** zien de andere telefoons Wim en alles wat hij eerder gedeeld heeft nog zoals voorheen

#### Scenario: Enige coordinator vertrekt
- **WHEN** de enige coordinator de gemeenschap verlaat
- **THEN** lukt dat zonder extra blokkade, en heeft de gemeenschap daarna geen coordinator meer

#### Scenario: Bevestiging geannuleerd
- **WHEN** de gebruiker in de bevestiging "Annuleren" kiest
- **THEN** blijft alles op het toestel bewaard
