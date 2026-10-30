# Spec Delta

## MODIFIED Requirements

### Requirement: Persoon als gemeenschapslid
Elk lid van de app SHALL een persoon kunnen toevoegen met voornaam, familienaam en optioneel een groep (Groep 1, Groep 2, ...) en een woonadres. De groep SHALL bij de persoon horen, niet bij het adres. Een persoon SHALL ook zonder woonadres en zonder groep kunnen bestaan; zonder groep toont de app "Geen groep". Voornaam, familienaam, groep en woonadres SHALL achteraf te wijzigen zijn. Personen zonder groep SHALL leesbaar blijven voor oudere versies van de app.

#### Scenario: Persoon zonder adres
- **WHEN** een hulpverlener in de opvang iemand aantreft die niet in de app staat en alleen naam en groep invoert
- **THEN** staat die persoon in het overzicht Mensen zonder woonadres en zonder icoon op de kaart

#### Scenario: Gezin met verschillende groepen
- **WHEN** Piet Jansen in Groep 3 staat en zijn inwonende zoon Tom in Groep 5
- **THEN** filtert de coordinator op Groep 5 en ziet hij Tom, maar Piet niet

#### Scenario: Persoon zonder groep
- **WHEN** de coordinator Anna de Vries invoert zonder groep en haar later bewerkt en Groep 2 kiest
- **THEN** staat Anna eerst met "Geen groep" in Mensen en daarna in Groep 2

#### Scenario: Oudere versie leest persoon zonder groep
- **WHEN** een toestel met een oudere 2.x-versie synchroniseert met een toestel waarop Anna zonder groep is ingevoerd
- **THEN** ontvangt en toont het oudere toestel Anna zonder dat de synchronisatie faalt

#### Scenario: Geen kwetsbaarheden meer
- **WHEN** de coordinator een persoon invoert of bewerkt
- **THEN** is er geen veld voor kwetsbaarheden, en eerder vastgelegde kwetsbaarheden worden nergens getoond

### Requirement: Filteren op mensen
Het overzicht SHALL filteren op: contact (nooit, langer dan een te kiezen aantal uren geleden), gezondheid, verblijf (inclusief een specifieke opvangplek), behoefte (categorie), groep (inclusief "Zonder groep") en hulpverlener (gekoppeld aan een lid). Personen die hulpverlener zijn SHALL in de lijst een zichtbaar label "Hulpverlener" hebben. Filters SHALL te combineren zijn en het aantal treffers SHALL zichtbaar zijn. Een filter SHALL ook op de kaart toegepast kunnen worden.

#### Scenario: Wie heeft niemand gesproken
- **WHEN** de coordinator filtert op Groep 3 en contact langer dan 12 uur geleden of nooit
- **THEN** ziet hij precies de personen in Groep 3 zonder contact in de laatste 12 uur, met het aantal

#### Scenario: Wie zijn hulpverleners
- **WHEN** de coordinator het snelfilter "Hulpverleners" kiest
- **THEN** ziet hij alleen personen die aan een hulpverlener gekoppeld zijn, elk met het label "Hulpverlener"

#### Scenario: Wie zit in de sporthal
- **WHEN** de coordinator filtert op verblijf "Sporthal"
- **THEN** ziet hij alle personen die op die opvangpin verblijven

#### Scenario: Wie heeft nog geen groep
- **WHEN** de coordinator na een import filtert op "Zonder groep"
- **THEN** ziet hij precies de personen zonder groep, met het aantal

### Requirement: Zelf status doorgeven
Een hulpverlener die aan een persoon gekoppeld is SHALL "Ik ben in orde" kunnen doorgeven, wat gezondheid gezond en contact "zelf" vastlegt, en daarna optioneel zijn verblijf en behoeften kunnen aanpassen.

Is de laatste melding over de gekoppelde persoon ouder dan een per toestel instelbaar aantal uren (standaard 6), dan SHALL de app een popup "Hoe gaat het met jou?" tonen die het gebruik van de app blokkeert tot de vraag beantwoord is, met "Ik ben in orde" en "Meer doorgeven". "Meer doorgeven" SHALL het eigen persoonsscherm openen; de popup SHALL terugkomen zodra dat scherm verlaten wordt zonder nieuwe eigen melding. Na beantwoorden SHALL de vraag nergens zichtbaar zijn tot de termijn opnieuw verstreken is. Daarnaast SHALL de app een Android-notificatie "Hoe gaat het met jou?" tonen met de actie "Ik ben in orde", en die herhalen na elke volgende termijn zonder melding.

#### Scenario: Hulpverlener meldt zich
- **WHEN** Wim, gekoppeld aan zijn persoon, in de popup op "Ik ben in orde" tikt
- **THEN** verdwijnt de popup en toont Wim gezond met laatste contact zojuist (zelf) bij alle leden na synchronisatie

#### Scenario: Herinnering bij verouderde status
- **WHEN** Wims laatste melding 7 uur oud is en de termijn 6 uur
- **THEN** krijgt Wim een notificatie "Hoe gaat het met jou?", en na "Ik ben in orde" in de notificatie verdwijnt die en is Wims laatste contact zojuist (zelf)

#### Scenario: Popup blokkeert tot beantwoord
- **WHEN** Wim de app opent terwijl zijn laatste melding 7 uur oud is
- **THEN** ziet hij de popup "Hoe gaat het met jou?" en kan hij de app niet gebruiken tot hij "Ik ben in orde" of "Meer doorgeven" kiest

#### Scenario: Meer doorgeven
- **WHEN** Wim in de popup "Meer doorgeven" kiest en op zijn persoonsscherm zijn verblijf op "Sporthal" zet
- **THEN** komt de popup niet terug als hij het scherm verlaat, omdat er een nieuwe eigen melding is

#### Scenario: Vraag verborgen na beantwoorden
- **WHEN** Wim een uur geleden "Ik ben in orde" doorgaf en de termijn 6 uur is
- **THEN** staat de vraag "Hoe gaat het met jou?" nergens in de app

## REMOVED Requirements

### Requirement: Kwetsbaarheden
**Reason**: Wordt in de praktijk niet gebruikt en maakt invoer en bezoek voller.
**Migration**: Geen; eerder vastgelegde kwetsbaarheden blijven in de events staan maar worden niet meer getoond of gefilterd.
