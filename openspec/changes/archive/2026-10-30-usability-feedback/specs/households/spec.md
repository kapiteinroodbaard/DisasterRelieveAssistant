# Spec Delta

## MODIFIED Requirements

### Requirement: Adresbezoek voor gebruik onder stress
Het adresscherm SHALL bovenaan tonen om welk adres en welke familie(s) het gaat, in de ernstkleur van het adres, met de bewoondheid en het laatste contact met een van de bewoners. Daaronder SHALL het scherm genummerde stappen tonen: (1) veiligheid van het pand, (2) per bewoner contact, gezondheid en verblijf, (3) behoeften per bewoner, (4) bezoek afronden. Veiligheid, gezondheid en verblijf SHALL elk met een dropdownmenu gekozen worden, waarbij de gekozen waarde zichtbaar is in zijn statuskleur. "Bezoek afronden" SHALL het contact vastleggen en het adresscherm sluiten. Foto's van het pand en de tijdlijn SHALL ingeklapt onderaan staan.

#### Scenario: Snel de status van een adres vastleggen
- **WHEN** een hulpverlener bij een adres aankomt en het adresscherm opent
- **THEN** kiest hij de veiligheid en per bewoner de gezondheid en het verblijf elk uit een dropdownmenu en rondt hij daarna met één knop het bezoek af

#### Scenario: Bezoek afronden legt contact vast
- **WHEN** een hulpverlener het bezoek afrondt nadat hij Piet en Ria heeft gezien
- **THEN** hebben Piet en Ria laatste contact zojuist door die hulpverlener, en bewoners voor wie hij "niet aangetroffen" koos niet

#### Scenario: Bezoek afronden sluit het scherm
- **WHEN** een hulpverlener die het adres vanaf de kaart opende op "Bezoek afronden" tikt
- **THEN** is het contact vastgelegd en staat hij weer op de kaart

## REMOVED Requirements

### Requirement: Adrespositie corrigeren
**Reason**: Wordt niet gebruikt; een adres uit de index heeft de juiste positie en een geprikt adres wordt bij het prikken goed gezet.
**Migration**: Geen; bestaande correcties (`address_corrected`) blijven in de projectie verwerkt, er kunnen alleen geen nieuwe meer gemaakt worden.
