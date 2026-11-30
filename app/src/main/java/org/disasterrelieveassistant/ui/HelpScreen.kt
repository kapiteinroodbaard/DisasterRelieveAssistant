package org.disasterrelieveassistant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.disasterrelieveassistant.core.i18n.tr

/** Voorbereiding en hulp (taak 6.3): checklist voor de wifi-router en het delen van de app. */
@Composable
fun HelpScreen(nav: Nav) {
    Column(Modifier.fillMaxSize()) {
        SubScreenBar(tr("Hulp en voorbereiding"), nav::back)
        Column(Modifier.padding(16.dp).verticalScrollable(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle(tr("Tijdens een ramp: begin bij Nu"))
            Text(tr("Het tabblad Nu laat zien wat er voor jou te doen is: weerswaarschuwingen, je taken (tik erop om ze te openen) en je eigen status. Na elke actie verschijnt onderaan een melding; met \"Ongedaan maken\" draai je een vergissing terug. Een rode balk bovenaan betekent dat delen met andere telefoons niet goed werkt: tik erop voor wat je moet doen."))

            SectionTitle(tr("Checklist wifi-router (vóór een ramp)"))
            listOf(
                tr("Zet \"client-isolatie\" / \"AP-isolatie\" / \"gastnetwerk-isolatie\" UIT. Anders kunnen telefoons elkaar niet bereiken."),
                tr("Laat multicast/broadcast toe (vaak standaard aan). Nodig om elkaar automatisch te vinden."),
                tr("Zorg dat de router werkt zonder internet (geen verplichte inlogpagina)."),
                tr("Leg een powerbank met de juiste kabel of adapter (12 V of USB) bij de router en test hoe lang hij meegaat."),
                tr("Noteer netwerknaam en wachtwoord op papier bij de router."),
                tr("Test met twee telefoons: zet delen aan op beide en controleer onder Meer → Gegevens delen dat ze elkaar zien."),
                tr("Werkt automatisch vinden niet? Gebruik Meer → Gegevens delen → Mijn netwerk-QR / QR scannen en de knop voor het testen van de verbinding."),
            ).forEachIndexed { i, s -> Text("${i + 1}. $s") }

            SectionTitle(tr("Vóór een ramp: telefoon"))
            Text(tr("Laat Bluetooth en wifi aanstaan en zet opties uit die Bluetooth of wifi na een aantal minuten automatisch uitschakelen. Herkent de app zo'n instelling, dan staat er bovenaan een rode balk; niet elk merk is uit te lezen."))

            SectionTitle(tr("Vóór een ramp: kaart"))
            Text(tr("Download minstens op één telefoon de offline kaart van jullie omgeving (Meer → Offline kaarten). Het wordt automatisch met alle leden gedeeld."))

            SectionTitle(tr("Vóór een ramp: mensen"))
            Text(tr("Voer de leden van de gemeenschap in (Mensen → Persoon): zoek het adres, vul de familienaam en per gezinslid een voornaam in en kies de groep. Met \"+ Nog iemand invoeren\" gaat het snel achter elkaar. Tijdens een ramp zie je dan meteen met wie nog geen contact is geweest. Hulpverleners die zelf lid zijn, kiezen bij hun eigen naam \"Dit ben ik\"."))
            Text(tr("Staan de leden in je telefooncontacten, dan kan het sneller met Mensen → Persoon → Importeren uit contacten: zoek op naam, vink aan wie erbij hoort (standaard staat niets aan) en tik op \"Importeer gereed\". Standaard zie je alleen contacten met een thuisadres; typ een naam om ook de rest te vinden. Je selectie blijft staan tijdens het zoeken."))

            SectionTitle(tr("Coordinators"))
            Text(tr("Wijs minstens twee of drie coordinators aan. Zonder coordinator kan niemand taken prioriteren of leden intrekken. De instellingen van de gemeenschap (naam, locatie, hoofdkwartier, weerregio, takenlimiet en data wissen) staan onder Meer → Gemeenschap."))

            SectionTitle(tr("Hulpverleners toelaten"))
            Text(tr("Iemand die meehelpt laat je in persoon toe: Mensen → Persoon → Iemand toelaten tot de app, of op het scherm van die persoon \"Deze persoon helpt mee\". Scan de QR-code op diens scherm en kies wie het is. Zodra de gegevens binnen zijn vraagt de app de nieuwe hulpverlener alleen nog: \"Ben jij …?\""))

            SectionTitle(tr("App installeren bij nieuwe hulpverleners"))
            Text(tr("Meer → App delen. Via wifi (QR met downloadlink) of een eigen wifi-netwerk van je telefoon; een router of internet is niet nodig. Bluetooth kan niet: Android weigert app-bestanden via Bluetooth. De ontvanger moet \"installeren uit onbekende bronnen\" toestaan."))

            SectionTitle(tr("Gegevens delen onderweg"))
            Text(tr("Telefoons wisselen automatisch gegevens uit zodra ze bij elkaar in de buurt zijn (Bluetooth of Wi-Fi Aware) of op hetzelfde wifi-netwerk zitten. Wie heen en weer reist, neemt alle updates mee."))
        }
    }
}
