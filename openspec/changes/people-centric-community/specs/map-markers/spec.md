# Spec Delta

## ADDED Requirements

### Requirement: Opvangplekken als verblijfplaats
Markeringen van het type onderdak/opvang, verzamelpunt en EHBO-post SHALL kiesbaar zijn als verblijfplaats van een persoon. Zo'n markering SHALL op de kaart en in de details het aantal personen tonen dat er verblijft, en vanuit de details naar het gefilterde overzicht Mensen leiden.

#### Scenario: Sporthal vult zich
- **WHEN** 23 personen als verblijf de opvangmarkering "Sporthal" hebben
- **THEN** toont de markering op de kaart "Sporthal (23)" en opent het aantikken de lijst van die 23 personen

#### Scenario: Opvang opgeheven
- **WHEN** de markering "Sporthal" wordt verwijderd terwijl er nog personen verblijven
- **THEN** krijgen die personen verblijf "onbekend" met de toelichting dat de opvangplek is opgeheven
