package com.info.oceancruise.managers

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

object FirebaseManager {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // ── YENİ: UID'yi cihaza kaydetmek için prefs anahtarı ──────────────
    private const val PREFS_ADI = "FirebaseManagerPrefs"
    private const val ANONIMUID_ANAHTARI = "anonim_uid"

    val mevcutKullanici: FirebaseUser? get() = auth.currentUser
    val kullaniciId: String? get() = auth.currentUser?.uid
    val girisYapildi: Boolean get() = auth.currentUser != null

    // ── ANONİM GİRİŞ — UID varsa aynı hesaba bağlan ──────────────────
    fun anonimGirisYap(
        context: android.content.Context,
        dataManager: DataManager,
        onSonuc: (Boolean) -> Unit
    ) {        // 1. Zaten oturum açık mı?
        val mevcutKullanici = auth.currentUser
        if (mevcutKullanici != null) {
            onSonuc(true)
            return
        }

        // 2. Daha önce anonim hesap oluşturulmuş mu?
        val prefs = context.getSharedPreferences(PREFS_ADI, android.content.Context.MODE_PRIVATE)
        val kayitliUid = prefs.getString(ANONIMUID_ANAHTARI, null)

        if (kayitliUid != null) {
            // Mevcut anonim hesap için custom token oluşturamayız,
            // ama signInAnonymously Firebase'de yeni hesap yaratır.
            // ÇÖZÜM: Firestore'daki veriyi UID ile çekip yerel prefs'e yüklüyoruz.
            auth.signInAnonymously()
                .addOnSuccessListener { sonuc ->
                    val yeniUid =
                        sonuc.user?.uid ?: run { onSonuc(false); return@addOnSuccessListener }

                    // Eski UID'ye ait veriyi Firestore'dan çek, yeni UID'ye taşı
                    if (yeniUid != kayitliUid) {
                        veriTasi(eskiUid = kayitliUid, yeniUid = yeniUid) {
                            prefs.edit().putString(ANONIMUID_ANAHTARI, yeniUid).apply()
                            profilYukle(dataManager) { onSonuc(true) }
                        }
                    } else {
                        profilYukle(dataManager) { onSonuc(true) }
                    }
                }
                .addOnFailureListener { onSonuc(false) }
            return
        }

        // 3. İlk kez anonim giriş
        auth.signInAnonymously()
            .addOnSuccessListener { sonuc ->
                val uid = sonuc.user?.uid
                if (uid != null) {
                    // UID'yi cihaza kaydet — bir sonraki açılışta tanınacak
                    prefs.edit().putString(ANONIMUID_ANAHTARI, uid).apply()
                }
                onSonuc(uid != null)
            }
            .addOnFailureListener { e ->
                android.util.Log.e("FirebaseManager", "Anonim giriş hatası: ${e.message}", e)
                onSonuc(false)
            }
    }

    // ── Firestore verisi eski UID'den yeni UID'ye taşınır ─────────────
    private fun veriTasi(eskiUid: String, yeniUid: String, onBitti: () -> Unit) {
        db.collection("kullanicilar").document(eskiUid).get()
            .addOnSuccessListener { belge ->
                if (belge.exists()) {
                    val veri = belge.data ?: run { onBitti(); return@addOnSuccessListener }
                    db.collection("kullanicilar").document(yeniUid)
                        .set(veri, com.google.firebase.firestore.SetOptions.merge())
                        .addOnCompleteListener { onBitti() }
                } else {
                    onBitti()
                }
            }
            .addOnFailureListener { onBitti() }
    }

    // ── ÇIKIŞ — anonim hesabın UID'sini KORUYORUZ ────────────────────
    fun cikisYap(context: android.content.Context, dataManager: DataManager): Boolean {
        dataManager.tumYerelVerileriTemizle()
        // NOT: anonim UID'yi silmiyoruz — misafir tekrar girince tanınsın
        auth.signOut()
        return true
    }

    // ── GOOGLE İLE GİRİŞ ──────────────────────────────────────────────
    fun googleIleGirisYap(
        idToken: String,
        dataManager: DataManager,           // ← ekle
        onSonuc: (basarili: Boolean, yeniKullanici: Boolean) -> Unit
    ) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val yeniMiydi = auth.currentUser?.isAnonymous == true

        val onBasari: (com.google.firebase.auth.AuthResult) -> Unit = { _ ->
            // Önce yerel veriyi temizle, sonra buluttan yükle
            if (!yeniMiydi) {
                dataManager.tumYerelVerileriTemizle()
            }
            profilYukle(dataManager) {
                onSonuc(true, yeniMiydi)
            }
        }

        auth.currentUser
            ?.linkWithCredential(credential)
            ?.addOnSuccessListener(onBasari)
            ?.addOnFailureListener {
                auth.signInWithCredential(credential)
                    .addOnSuccessListener(onBasari)
                    .addOnFailureListener { onSonuc(false, false) }
            }
            ?: auth.signInWithCredential(credential)
                .addOnSuccessListener(onBasari)
                .addOnFailureListener { onSonuc(false, false) }
    }

    /** Kullanıcı profilini Firestore'a yazar (merge: mevcut alanlar korunur) */
    fun profilKaydet(
        altın: Int,
        enYuksekSkor: Int,
        seviyeler: Map<String, Int>,        // {"TERS": 5, "BALINA": 3, ...}
        karakterKilitleri: Map<String, Boolean>,
        upgradeler: Map<String, Int>,
        onSonuc: ((Boolean) -> Unit)? = null
    ) {
        val uid = kullaniciId ?: return

        val veri = mapOf(
            "altin" to altın,
            "enYuksekSkor" to enYuksekSkor,
            "seviyeler" to seviyeler,
            "karakterKilitleri" to karakterKilitleri,
            "upgradeler" to upgradeler,
            "sonGuncelleme" to com.google.firebase.Timestamp.now()
        )

        db.collection("kullanicilar")
            .document(uid)
            .set(veri, SetOptions.merge())
            .addOnSuccessListener { onSonuc?.invoke(true) }
            .addOnFailureListener { onSonuc?.invoke(false) }
    }

    /** Firestore'dan veri çekip DataManager'ı günceller */
    fun profilYukle(
        dataManager: DataManager,
        onSonuc: (Boolean) -> Unit
    ) {
        val uid = kullaniciId ?: run { onSonuc(false); return }

        db.collection("kullanicilar")
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    onSonuc(true); return@addOnSuccessListener
                }

                // Altın
                doc.getLong("altin")?.toInt()?.let {
                    dataManager.altiniKaydet(it)
                }
                // En yüksek skor
                doc.getLong("enYuksekSkor")?.toInt()?.let {
                    dataManager.enYuksekSkoruKaydet(it)
                }
                // Karakter seviyeleri
                (doc.get("seviyeler") as? Map<*, *>)?.forEach { (k, v) ->
                    dataManager.karakterSeviyesiKaydet(k.toString(), (v as Long).toInt())
                }
                // Karakter kilitleri
                (doc.get("karakterKilitleri") as? Map<*, *>)?.forEach { (k, v) ->
                    if (v as? Boolean == true)
                        dataManager.karakterKilitAcBuluttan(k.toString())
                }

                onSonuc(true)
            }
            .addOnFailureListener { onSonuc(false) }
    }

    // ════════════════════════════════════════════════════════════════
    // LİDERLİK TABLOSU
    // ════════════════════════════════════════════════════════════════

    fun skoruGonder(
        skor: Int,
        kullaniciAdi: String,
        karakterTipi: String
    ) {
        val uid = kullaniciId ?: return

        // Önce mevcut skoru kontrol et — düşükse gönderme
        db.collection("liderlik")
            .document(uid)
            .get()
            .addOnSuccessListener { doc ->
                val mevcutSkor = doc.getLong("skor")?.toInt() ?: 0
                if (skor <= mevcutSkor) return@addOnSuccessListener

                val veri = mapOf(
                    "uid" to uid,
                    "kullaniciAdi" to kullaniciAdi,
                    "skor" to skor,
                    "karakterTipi" to karakterTipi,
                    "zaman" to com.google.firebase.Timestamp.now()
                )
                db.collection("liderlik").document(uid).set(veri)
            }
    }

    /** İlk 50 skoru çeker */
    fun liderlikGetir(
        onSonuc: (List<LiderlikGirisi>) -> Unit
    ) {
        db.collection("liderlik")
            .orderBy("skor", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .limit(50)
            .get()
            .addOnSuccessListener { snapshot ->
                val liste = snapshot.documents.mapIndexedNotNull { index, doc ->
                    LiderlikGirisi(
                        sira = index + 1,
                        uid = doc.getString("uid") ?: "",
                        kullaniciAdi = doc.getString("kullaniciAdi") ?: "???",
                        skor = doc.getLong("skor")?.toInt() ?: 0,
                        karakterTipi = doc.getString("karakterTipi") ?: "TERS",
                        benimMi = doc.getString("uid") == kullaniciId
                    )
                }
                onSonuc(liste)
            }
            .addOnFailureListener { onSonuc(emptyList()) }
    }


    data class LiderlikGirisi(
        val sira: Int,
        val uid: String,
        val kullaniciAdi: String,
        val skor: Int,
        val karakterTipi: String,
        val benimMi: Boolean
    )
}