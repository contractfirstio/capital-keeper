package capitalkeeper

import capitalkeeper.gateway.DailyPrice

interface RotationStore {
    fun config(): RotationConfig
    fun saveConfig(config: RotationConfig)
    fun book(): List<HeldPosition>
    fun saveBook(positions: List<HeldPosition>)
    fun exits(): List<ExitMark>
    fun saveExits(exits: List<ExitMark>)
    fun replacePrices(symbol: String, prices: List<DailyPrice>)
    fun prices(): Map<String, List<DailyPrice>>
}

expect fun openRotationStore(): RotationStore
