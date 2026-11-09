## MODIFIED Requirements

### Requirement: Contact met een persoon
Per persoon SHALL contact vastgelegd kunnen worden met tijdstip en wie het vastlegde, met één knop "Contact gehad"; hoe het contact was (gezien of gebeld) SHALL niet gevraagd worden. Contact via een statuswijziging of zelf doorgegeven SHALL als "via een ander" of "zelf doorgegeven" getoond blijven. De persoon SHALL het laatste contact tonen; een persoon zonder contact SHALL als "nog geen contact" getoond worden. Eerder vastgelegd contact "gebeld" SHALL leesbaar blijven.

#### Scenario: Contact gehad
- **WHEN** een hulpverlener Tom aan de telefoon had en op "Contact gehad" tikt
- **THEN** toont Tom laatste contact zojuist door die hulpverlener

#### Scenario: Via de buurvrouw
- **WHEN** een hulpverlener hoort van de buurvrouw dat Tom bij zijn zus is en dat als verblijf vastlegt
- **THEN** toont Tom laatste contact zojuist door die hulpverlener, via een ander
