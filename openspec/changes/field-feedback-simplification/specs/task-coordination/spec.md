## MODIFIED Requirements

### Requirement: Toewijzing door coordinator
Een beheerder SHALL een taak aan een hulpverlener kunnen toewijzen door die te kiezen in een dropdown die per hulpverlener het aantal lopende taken ten opzichte van de takenlimiet toont, ook als die daarmee boven de takenlimiet komt. Omdat hulpverleners taken met een prioriteit zelf oppakken, SHALL toewijzen standaard ingeklapt staan onder "Zelf iemand vragen (optioneel)". De hulpverlener SHALL na een toewijzing gevraagd worden een taak terug te geven of de overschrijding te accepteren.

#### Scenario: Toewijzing boven de limiet
- **WHEN** bij takenlimiet 2 de coordinator een taak toewijst aan een hulpverlener met al 2 lopende taken
- **THEN** krijgt de hulpverlener bij synchronisatie een melding en kiest hij een taak om terug te geven of accepteert hij 3 taken

#### Scenario: Coordinator doet niets
- **WHEN** de coordinator een taak een prioriteit geeft en "Zelf iemand vragen" niet openklapt
- **THEN** ziet hij geen toewijzingsveld en kunnen hulpverleners de taak zelf oppakken

### Requirement: Taakupdates
Aangemelde hulpverleners en beheerders SHALL updateberichten aan een taak kunnen toevoegen, eventueel met foto. Updates SHALL in tijdsvolgorde met auteur getoond worden. Verlaat iemand het taakscherm met een getypt maar niet geplaatst bericht, dan SHALL de app vragen het te plaatsen of weg te gooien.

#### Scenario: Voortgang graafwerk
- **WHEN** een hulpverlener bij de graaftaak de update "Nodig: water en een koevoet" plaatst
- **THEN** ziet de coordinator die update na synchronisatie bij de taak

#### Scenario: Bericht vergeten te plaatsen
- **WHEN** een hulpverlener een bericht typt en op terug drukt
- **THEN** vraagt de app "Bericht plaatsen?" en wordt het na "Plaatsen" gedeeld
