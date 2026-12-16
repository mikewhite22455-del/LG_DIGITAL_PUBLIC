package com.example.demo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

class ReviewTradingActivity : ComponentActivity() {
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface {
                    var session by remember {
                        mutableStateOf(ReviewTradingSession.start(ReviewTradingSession.Venue.KRAKEN, ReviewTradingSession.Currency.CAD))
                    }
                    fun localAmount(minor: Int) =
                        String.format(Locale.CANADA, "%s %.2f", session.currency.name, minor / 100.0)
                    Column(
                        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
                            .verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Sample trading demo", style = MaterialTheme.typography.headlineSmall)
                        Text("Illustrative sample prices and funds only. Orders stay on this screen and never reach an exchange. Venue and currency labels are examples, not a list of live pairs.")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReviewTradingSession.Venue.values().forEach { venue ->
                                FilterChip(selected = session.venue == venue, onClick = {
                                    if (session.venue != venue) session = ReviewTradingSession.start(venue, session.currency)
                                }, label = { Text(venue.name) })
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReviewTradingSession.Currency.values().forEach { currency ->
                                FilterChip(selected = session.currency == currency, onClick = {
                                    if (session.currency != currency) session = ReviewTradingSession.start(session.venue, currency)
                                }, label = { Text(currency.name) })
                            }
                        }
                        Text("Sample balance: ${localAmount(session.cashMinor)} · ${session.units} sample units")
                        Text("Order status: ${session.state.name} · Reserved: ${localAmount(session.reservedMinor)}")
                        Text("Changing venue or currency resets the sample session.")
                        Button(
                            onClick = { session = session.buyMarket() },
                            enabled = session.state != ReviewTradingSession.State.OPEN &&
                                session.cashMinor >= session.marketPriceMinor() + session.feeMinor()
                        ) { Text("Sample market buy: ${localAmount(session.marketPriceMinor())}") }
                        Button(
                            onClick = { session = session.placeLimit() },
                            enabled = session.state != ReviewTradingSession.State.OPEN &&
                                session.cashMinor >= session.limitPriceMinor() + session.feeMinor()
                        ) { Text("Place sample limit: ${localAmount(session.limitPriceMinor())}") }
                        Text("Sample fee: ${localAmount(session.feeMinor())}")
                        OutlinedButton(
                            onClick = { session = session.cancelLimit() },
                            enabled = session.state == ReviewTradingSession.State.OPEN
                        ) { Text("Cancel sample limit") }
                        OutlinedButton(onClick = {
                            session = ReviewTradingSession.start(session.venue, session.currency)
                        }) { Text("Reset sample balances") }
                        OutlinedButton(onClick = { finish() }) { Text("Close demo") }
                    }
                }
            }
        }
    }
}
