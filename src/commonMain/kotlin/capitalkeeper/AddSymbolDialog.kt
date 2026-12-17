package capitalkeeper

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import capitalkeeper.gateway.Gateway
import capitalkeeper.gateway.InstrumentListing
import capitalkeeper.theme.BrandRed
import capitalkeeper.theme.DarkBackground
import capitalkeeper.theme.LossRed
import capitalkeeper.theme.SurfaceDark
import capitalkeeper.theme.TableHeaderBg
import capitalkeeper.theme.TextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun AddSymbolDialog(
    gateway: Gateway,
    onDismiss: () -> Unit,
    onAdd: (WatchSymbol) -> Unit,
) {
    var symbol by remember { mutableStateOf("") }
    var resolving by remember { mutableStateOf(false) }
    var lookupFinished by remember { mutableStateOf(false) }
    var listings by remember { mutableStateOf<List<InstrumentListing>>(emptyList()) }
    var selected by remember { mutableStateOf<InstrumentListing?>(null) }
    var session by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(symbol) {
        val trimmed = symbol.trim()
        selected = null
        session = null
        listings = emptyList()
        lookupFinished = false
        if (trimmed.length < 2) {
            resolving = false
            return@LaunchedEffect
        }
        resolving = true
        delay(400)
        val found = gateway.resolve(trimmed)
        listings = found
        if (found.size == 1) {
            selected = found.first()
            session = found.first().session
        }
        resolving = false
        lookupFinished = true
    }

    val chosen = selected
    val canAdd = symbol.isNotBlank() && lookupFinished && !resolving && chosen != null && session != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Text("Add to watchlist", color = Color.White, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Symbol",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                )
                OutlinedTextField(
                    value = symbol,
                    onValueChange = { symbol = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = DarkBackground,
                        unfocusedContainerColor = DarkBackground,
                        focusedBorderColor = TableHeaderBg,
                        unfocusedBorderColor = TableHeaderBg,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                    ),
                )
                when {
                    resolving -> {
                        Text("Resolving company name…", color = TextSecondary, fontSize = 12.sp)
                        Text("Looking up instrument…", color = TextSecondary, fontSize = 12.sp)
                    }
                    symbol.trim().length < 2 -> {
                        Text(
                            "Enter a symbol to resolve market and currency.",
                            color = TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    lookupFinished && listings.isEmpty() -> {
                        Text("No listing found.", color = TextSecondary, fontSize = 12.sp)
                    }
                }
                if (lookupFinished && listings.size > 1) {
                    ListingPicker(
                        listings = listings,
                        selected = chosen,
                        onSelect = { listing ->
                            selected = listing
                            session = listing.session
                        },
                    )
                }
                if (chosen != null && session != null) {
                    ListingDetails(listing = chosen, session = session!!)
                }
                if (lookupFinished && listings.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("US", "EUR", "HK").forEach { zone ->
                            FilterChip(
                                selected = session == zone,
                                onClick = { session = zone },
                                label = { Text(zone, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = DarkBackground,
                                    labelColor = TextSecondary,
                                    selectedContainerColor = BrandRed.copy(alpha = 0.35f),
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val listing = selected ?: return@Button
                    val zone = session ?: return@Button
                    onAdd(listing.toWatchSymbol(zone))
                },
                enabled = canAdd,
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}

@Composable
private fun ListingDetails(listing: InstrumentListing, session: String) {
    Text(
        text = listing.companyName,
        color = Color.White,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        text = "From IB: ${listing.venueLine}",
        color = TextSecondary,
        fontSize = 12.sp,
    )
    Text(
        text = "Trading session: $session · ${currencyFor(session)}",
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
    )
    Text(
        text = lotLine(listing),
        color = TextSecondary,
        fontSize = 12.sp,
    )
}

@Composable
private fun ListingPicker(
    listings: List<InstrumentListing>,
    selected: InstrumentListing?,
    onSelect: (InstrumentListing) -> Unit,
) {
    Text(
        text = "Listing / exchange",
        color = TextSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
    )
    Text(
        text = if (selected == null) {
            "Multiple venues found — select one to continue."
        } else {
            "Selected listing:"
        },
        color = if (selected == null) LossRed else TextSecondary,
        fontSize = 12.sp,
    )
    listings.forEach { listing ->
        val picked = selected?.contractId == listing.contractId
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(if (picked) BrandRed.copy(alpha = 0.2f) else DarkBackground)
                .border(1.dp, if (picked) Color.White else TableHeaderBg, RoundedCornerShape(6.dp))
                .clickable { onSelect(listing) }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(
                selected = picked,
                onClick = { onSelect(listing) },
                colors = RadioButtonDefaults.colors(
                    selectedColor = BrandRed,
                    unselectedColor = TextSecondary,
                ),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = listing.venueLine,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = listing.companyName,
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

private fun InstrumentListing.toWatchSymbol(session: String) = WatchSymbol(
    symbol = symbol,
    companyName = companyName,
    venueLine = venueLine,
    session = session,
    currency = currencyFor(session),
    exchange = exchange,
    primaryExchange = primaryExchange,
    contractId = contractId,
    minimumSize = minimumSize,
    sizeStep = sizeStep,
    minimumTick = minimumTick,
    priceBands = priceBands.joinToString(",") { "${it.lowEdge}:${it.increment}" },
    securityType = securityType,
)

private fun currencyFor(session: String): String = when (session) {
    "HK" -> "HKD"
    "EUR" -> "GBP"
    else -> "USD"
}

private fun lotLine(listing: InstrumentListing): String {
    val size = if (listing.minimumSize == 1 && listing.sizeStep == 1) {
        "1 share minimum"
    } else {
        "Min ${listing.minimumSize}, step ${listing.sizeStep}"
    }
    val scaled = (listing.minimumTick * 100).roundToInt()
    val tick = "${scaled / 100}.${(scaled % 100).toString().padStart(2, '0')}"
    return "$size · Min tick $tick"
}
