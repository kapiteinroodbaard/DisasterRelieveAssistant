## MODIFIED Requirements

### Requirement: Adresbezoek voor gebruik onder stress
Het adresscherm SHALL bovenaan tonen om welk adres en welke familie(s) het gaat, in de ernstkleur van het adres, met de bewoondheid en het laatste contact met een van de bewoners. Daaronder SHALL het scherm genummerde stappen tonen: (1) veiligheid van het pand, (2) per bewoner aangetroffen of niet thuis, gezondheid en verblijf, (3) behoeften per bewoner, (4) bezoek afronden. Veiligheid, gezondheid en verblijf SHALL elk met een dropdownmenu gekozen worden, waarbij de gekozen waarde zichtbaar is in zijn statuskleur. Per bewoner SHALL een expliciete keuze "Aangetroffen" of "Niet thuis" staan, standaard "Aangetroffen". "Bezoek afronden" SHALL vast onderaan het scherm staan, het contact vastleggen voor de aangetroffen bewoners, met "Ongedaan maken" bevestigen wat is vastgelegd en het adresscherm sluiten. Foto's van het pand en de tijdlijn SHALL ingeklapt onderaan staan.

#### Scenario: Snel de status van een adres vastleggen
- **WHEN** een hulpverlener bij een adres aankomt en het adresscherm opent
- **THEN** kiest hij de veiligheid en per bewoner de gezondheid en het verblijf elk uit een dropdownmenu en rondt hij daarna met de knop onderaan het bezoek af, zonder naar die knop te hoeven scrollen

#### Scenario: Bezoek afronden legt contact vast
- **WHEN** een hulpverlener het bezoek afrondt nadat hij bij Piet en Ria "Aangetroffen" en bij Tom "Niet thuis" liet staan
- **THEN** hebben Piet en Ria laatste contact zojuist door die hulpverlener en Tom niet, en meldt de app "✓ Contact vastgelegd met 2 van 3 bewoners" met "Ongedaan maken"

#### Scenario: Bezoek afronden sluit het scherm
- **WHEN** een hulpverlener die het adres vanaf de kaart opende op "Bezoek afronden" tikt
- **THEN** is het contact vastgelegd en staat hij weer op de kaart

#### Scenario: Niemand thuis
- **WHEN** een hulpverlener bij alle bewoners "Niet thuis" kiest
- **THEN** zegt de knop onderaan "Afronden: niemand thuis" en legt hij geen contact vast
