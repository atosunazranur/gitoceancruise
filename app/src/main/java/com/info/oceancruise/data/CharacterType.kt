package com.info.oceancruise.data
enum class CharacterType(
    val speed: Float,
    val friction: Float,
    val orijinalSolaBakiyor: Boolean = false
) {
    TERS(       14f, 0.85f, orijinalSolaBakiyor = true),   // tersbalik    → sola bakıyor
    YILANBAL(   16f, 0.86f, orijinalSolaBakiyor = true),  // yilanbaligi  → sağa bakıyor
    BALINA(     15f, 0.83f, orijinalSolaBakiyor = true),  // balina       → sağa bakıyor
    YUUNUS(     16f, 0.85f, orijinalSolaBakiyor = true),   // yuunusbaligi → sola bakıyor
    YUNUSBALIK( 15f, 0.86f, orijinalSolaBakiyor = true),   // yunusbaligim → sola bakıyor
    BALIK(      18f, 0.87f, orijinalSolaBakiyor = true)    // balik        → sola bakıyor
}
