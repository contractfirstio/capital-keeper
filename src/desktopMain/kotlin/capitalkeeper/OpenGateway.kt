package capitalkeeper

import capitalkeeper.gateway.Gateway
import capitalkeeper.ib.GatewayAddress
import capitalkeeper.ib.IbClient

private const val LIVE_GATEWAY = "ib://127.0.0.1:4001"

actual fun openGateway(): Gateway {
    val url = System.getProperty(GATEWAY_URL_PROPERTY) ?: LIVE_GATEWAY
    return IbClient(GatewayAddress.parse(url))
}
