package hu.rmz.whistscore.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import hu.rmz.whistscore.model.Rules

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text("•", modifier = Modifier.width(16.dp), color = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun RulesScreen(app: AppState) {
    Scaffold(topBar = { AppTopBar("Szabályok", onBack = { app.back() }) }) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionTitle("Játékosok és lapok")
            InfoCard {
                Bullet("4, 5 vagy 6 játékos játszhat.")
                Bullet("A legkisebb lap a játékosszámtól függ: 4 játékos → 7-es, 5 játékos → 5-ös, 6 játékos → 3-as.")
                Bullet("Lapok sorrendje növekvően: ${Rules.cardOrder.joinToString(", ")}.")
                Bullet("Ülésrend: az első játékos kezd, az utolsó oszt az első körben. Az osztás körbe jár, mindig az osztó bal oldalán ülő kezd.")
            }

            SectionTitle("Körök menete")
            InfoCard {
                Bullet("Annyi 1-es kör, ahány játékos van, majd 2, 3, 4, 5, 6, 7 (mindegyikből egy), majd annyi 8-as, ahány játékos, majd vissza 7…2, végül ismét annyi 1-es, ahány játékos.")
                Bullet("Így 4 játékosnál 24, 5-nél 27, 6-nál 30 kör van.")
                Bullet("Van tromf, kivéve a 8-as köröket.")
                Bullet("Alapszabály: színre színt; ha nincs, tromfot; ha az sincs, bármit.")
                Bullet("A játéknak akkor van vége, ha az összes kört lejátszották.")
            }

            SectionTitle("Tippelés")
            InfoCard {
                Bullet("Minden kör elején, az osztó bal oldalán ülővel kezdve, mindenki megtippeli, hány ütést visz.")
                Bullet("Senki sem tippelhet többet, mint ahány lapot abban a körben kapott.")
                Bullet("Az utolsónak tippelő (az osztó) nem mondhat annyit, hogy a tippek összege pont a kiosztott lapok száma legyen. Ezért valaki mindig bukik.")
                Bullet("Az alkalmazás mutatja a tippek összegét és hogy mennyivel van fölé vagy alá licitálva a lapszámhoz képest.")
            }

            SectionTitle("Pontozás")
            InfoCard {
                Bullet("Mindenki 0 ponttal indul.")
                Bullet("Talált tipp: 5 pont + 1 pont minden ütésért (pl. 2-t tippelt és 2-t vitt: +7).")
                Bullet("Bukás: annyiszor −1 pont, ahánnyal mellétippelt (pl. 2-t tippelt, 4-et vitt: −2).")
                Bullet("Díjazás felfelé: legalább 5 egymás utáni talált kör után +5 pont, de ezekben összesen legalább 5 ütésnek kell lennie (amíg nincs meg az 5 ütés, a sorozat folytatódhat).")
                Bullet("Díjazás lefelé: 5 egymás utáni bukás −5 pont.")
                Bullet("Az 1-es körök nem számítanak a díjazáshoz (a sorozatot sem szakítják meg).")
                Bullet("Díjazás után (felfelé vagy lefelé) a számláló elölről kezdődik. Bukás a talált-sorozatot, talált kör a bukás-sorozatot nullázza.")
            }

            SectionTitle("Győzelem")
            InfoCard {
                Bullet("A játék végén az nyer, akinek a legtöbb pontja van.")
                Bullet("Kivétel: aki egy adott ponton bejelentette, hogy 0-ra megy, és a játék végén pontosan 0 pontja van, az nyer.")
            }

            SectionTitle("Az alkalmazás használata")
            InfoCard {
                Text("Egy kör lépései", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Bullet("Tippelés: a soron következő játékos tippjét egy gombnyomással lehet beírni. A tiltott érték nem választható.")
                Bullet("Játék: a „Kör vége” gombbal lehet az eredményekre lépni.")
                Bullet("Eredmény: csak a bukókat kell bejelölni és az eltérést (− kevesebbet, + többet vitt). Ha a hiányzó ütésekből egyértelmű, az eltérés automatikusan kitöltődik. Az alkalmazás ellenőrzi, hogy az ütések összege egyezik-e a lapszámmal.")
                Spacer(Modifier.height(6.dp))
                Bullet("Minden lépés visszavonható és újra végrehajtható (nyilak fent).")
                Bullet("A játék szüneteltethető és később folytatható; a szünet nem számít bele a körök idejébe.")
                Bullet("A becsült hátralevő idő az eddigi tempóból számol, a körök lapszámával arányosan.")
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
