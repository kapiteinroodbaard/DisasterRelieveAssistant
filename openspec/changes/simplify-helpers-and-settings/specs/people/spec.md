## MODIFIED Requirements

### Requirement: Zelfregistratie
Na het aanmaken van een community en na het toetreden (zodra de eerste synchronisatie rond is) SHALL de app één keer vragen wie de gebruiker is. Na het toetreden SHALL de app eerst een scherm met een laadbalk tonen dat de eerste synchronisatie volgt; de vraag SHALL pas komen als de community binnen is. De gebruiker MAY het laadscherm overslaan; de vraag blijft dan uit tot de synchronisatie gelukt is. Had het toelatende lid een persoon gekozen, dan SHALL de vraag "Ben jij …?" zijn (zie community-identity). Anders SHALL de gebruiker op naam zoeken (zonder op hoofdletters en accenten te letten) in grote rijen met naam, adres en huisgenoten; een tik op een rij koppelt hem en opent het persoonsscherm. Zonder treffer SHALL hij zichzelf en zijn gezin invoeren; zijn er personen met een gelijkende naam, dan SHALL de app eerst vragen of hij toch een nieuwe persoon wil maken. "Later" SHALL een kleine tekstlink zijn; wie overslaat SHALL het later vanuit Mensen kunnen doen.

#### Scenario: Coordinator registreert zijn gezin
- **WHEN** Wim een nieuwe community aanmaakt
- **THEN** vraagt de app wie hij is, voert Wim zichzelf, zijn vrouw en kinderen in op zijn adres, en is Wim daarna gekoppeld aan zijn persoon

#### Scenario: Eerste synchronisatie vóór "Wie ben jij?"
- **WHEN** Kees de uitnodiging scant en het toestel van de coordinator in de buurt is
- **THEN** ziet Kees een laadbalk "120 van 450 gegevens ontvangen", en vraagt de app pas wie hij is als alle 450 binnen zijn

#### Scenario: Hulpverlener stond al in de lijst
- **WHEN** Kees toetreedt terwijl de coordinator "Kees de Boer" al had ingevoerd, en Kees "kees boer" typt
- **THEN** ziet Kees zichzelf als rij met adres en huisgenoten, koppelt hij met één tik en controleert hij zijn gegevens en status

#### Scenario: Dubbel invoeren voorkomen
- **WHEN** Kees "Ik sta er niet in" kiest terwijl "Kees de Boer" in de lijst staat
- **THEN** vraagt de app "Er staat al een Kees de Boer in de app. Toch een nieuwe persoon maken?" en maakt hij pas na "Ja, nieuwe persoon" een nieuwe persoon

### Requirement: Zelf status doorgeven
Een hulpverlener die aan een persoon gekoppeld is SHALL "Ik ben in orde" kunnen doorgeven, wat gezondheid gezond en contact "zelf" vastlegt, en daarna optioneel zijn verblijf en behoeften kunnen aanpassen.

Is de laatste melding over de gekoppelde persoon ouder dan 6 uur, dan SHALL de app een popup "Hoe gaat het met jou?" tonen die het gebruik van de app blokkeert tot de vraag beantwoord is, met "Ik ben in orde" en "Meer doorgeven". "Meer doorgeven" SHALL het eigen persoonsscherm openen; de popup SHALL terugkomen zodra dat scherm verlaten wordt zonder nieuwe eigen melding. Na beantwoorden SHALL de vraag nergens zichtbaar zijn tot de termijn opnieuw verstreken is. Daarnaast SHALL de app een Android-notificatie "Hoe gaat het met jou?" tonen met de actie "Ik ben in orde", en die herhalen na elke volgende termijn zonder melding.

#### Scenario: Hulpverlener meldt zich
- **WHEN** Wim, gekoppeld aan zijn persoon, in de popup op "Ik ben in orde" tikt
- **THEN** verdwijnt de popup en toont Wim gezond met laatste contact zojuist (zelf) bij alle leden na synchronisatie

#### Scenario: Herinnering bij verouderde status
- **WHEN** Wims laatste melding 7 uur oud is
- **THEN** krijgt Wim een notificatie "Hoe gaat het met jou?", en na "Ik ben in orde" in de notificatie verdwijnt die en is Wims laatste contact zojuist (zelf)

#### Scenario: Popup blokkeert tot beantwoord
- **WHEN** Wim de app opent terwijl zijn laatste melding 7 uur oud is
- **THEN** ziet hij de popup "Hoe gaat het met jou?" en kan hij de app niet gebruiken tot hij "Ik ben in orde" of "Meer doorgeven" kiest

#### Scenario: Meer doorgeven
- **WHEN** Wim in de popup "Meer doorgeven" kiest en op zijn persoonsscherm zijn verblijf op "Sporthal" zet
- **THEN** komt de popup niet terug als hij het scherm verlaat, omdat er een nieuwe eigen melding is

#### Scenario: Vraag verborgen na beantwoorden
- **WHEN** Wim een uur geleden "Ik ben in orde" doorgaf
- **THEN** staat de vraag "Hoe gaat het met jou?" nergens in de app

### Requirement: Behoeften en hulpaanbod per persoon
Een persoon SHALL nul of meer behoeften hebben met een categorie (medisch, medicatie, water en voedsel, onderdak, vervoer, overig) en een tekst. Elke behoefte SHALL als afzonderlijke taak bij de coordinator binnenkomen. De app SHALL geen hulpaanbod meer tonen of laten invoeren; eerder vastgelegd hulpaanbod SHALL genegeerd worden zonder fouten.

#### Scenario: Medicatie nodig
- **WHEN** een hulpverlener bij Ria de behoefte "medicatie: insuline bijna op" vastlegt
- **THEN** verschijnt er een taak voor Ria in het overzicht van de coordinator en filtert de coordinator op behoefte medicatie en ziet hij Ria

#### Scenario: Behoefte vervalt
- **WHEN** Ria's behoefte "water" niet meer nodig is en een hulpverlener die na een bevestiging verwijdert
- **THEN** verdwijnen de behoefte en de bijbehorende taak bij alle leden na synchronisatie, staat "behoefte vervallen" in Ria's tijdlijn, en komt de behoefte niet terug als het oorspronkelijke event later nog eens binnenkomt

#### Scenario: Oud hulpaanbod in het log
- **WHEN** een toestel een eerder vastgelegd hulpaanbod van een oudere versie ontvangt
- **THEN** verwerkt het de synchronisatie zonder fouten en toont het nergens hulpaanbod
