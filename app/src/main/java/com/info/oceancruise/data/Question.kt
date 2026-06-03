package com.info.oceancruise.data

import java.util.ArrayDeque
import kotlin.random.Random

/**
 * Tek bir soruyu temsil eden veri modeli (metin tabanlı, 7+ yaş için).
 *
 * DEĞİŞİKLİKLER:
 *   - generateRandomQuestion() artık son soruları hatırlıyor (tekrar önleme)
 *   - Her yaş grubuna daha geniş soru havuzu eklendi
 *   - Aynı soru üst üste gelemiyor
 */
data class Question(
    val text: String,
    val options: List<Int>,
    val correctIndex: Int,
    val hint: String,
    val explanation: String
) {
    companion object {

        // Son üretilen soruların metni — tekrar engeli
        private val soruGecmisi = ArrayDeque<String>(10)
        private const val MAX_GECMIS = 5  // Bu kadar soruyu hatırla, tekrar etme

        /**
         * Soruyu geçmişe ekler.
         * Kapasite aşılırsa en eskiyi siler.
         */
        private fun gecmiseEkle(soruMetni: String) {
            if (soruGecmisi.size >= MAX_GECMIS) soruGecmisi.removeFirst()
            soruGecmisi.addLast(soruMetni)
        }

        /**
         * Bu soru daha önce sorulduysa true döner.
         */
        private fun gecmisteVar(soruMetni: String): Boolean =
            soruGecmisi.contains(soruMetni)

        /**
         * Tekrarsız soru üretir. Maksimum 15 deneme yapar,
         * bulamazsa en az yeni olanı döner.
         */
        fun generateRandomQuestion(userAge: Int, type: String): Question {
            var deneme = 0
            var soru: Question
            do {
                soru = _uretiSoru(userAge, type)
                deneme++
            } while (gecmisteVar(soru.text) && deneme < 15)

            gecmiseEkle(soru.text)
            return soru
        }

        /**
         * Geçmiş takibi olmadan tek soru üretir (iç kullanım).
         */
        private fun _uretiSoru(userAge: Int, type: String): Question {

            var correctAnswer = 0
            var questionText = ""
            var hintText = ""
            var explanationText = ""
            var n1_val_global = 1

            when {

                // ── 7 yaş altı (savunma) ──────────────────────────────────
                userAge < 7 -> {
                    val n1 = Random.nextInt(1, 6)
                    val n2 = Random.nextInt(1, 6)
                    correctAnswer = n1 + n2
                    questionText = "$n1 + $n2 = ?"
                    hintText = "💡 Parmaklarınla sayarak bulabilirsin!"
                    explanationText = "Doğru cevap $correctAnswer."
                }

                // ── 7–12 YAŞ ─────────────────────────────────────────────
                userAge in 7..12 -> {
                    if (type == "times") {
                        // Daha geniş aralık: 2-12 arası — tekrar azalır
                        val n1 = Random.nextInt(2, 13)
                        val n2 = Random.nextInt(2, 13)
                        n1_val_global = n1
                        correctAnswer = n1 * n2
                        questionText = "$n1 × $n2 = ?"
                        hintText = "💡 0 ve 1 kurallarını unutma!"
                        explanationText = "$n1 × $n2 = $correctAnswer"
                    } else {
                        // Toplama: iki farklı aralık rastgele seçilir
                        val strateji = Random.nextInt(3)
                        val (n1, n2) = when (strateji) {
                            0 -> Pair(Random.nextInt(10, 50), Random.nextInt(10, 50))
                            1 -> Pair(Random.nextInt(50, 100), Random.nextInt(10, 50))
                            else -> Pair(Random.nextInt(20, 80), Random.nextInt(20, 80))
                        }
                        correctAnswer = n1 + n2
                        questionText = "$n1 + $n2 = ?"
                        hintText = "💡 Onluklara ayırarak topla!"
                        explanationText = "$n1 + $n2 = $correctAnswer"
                    }
                }

                // ── 13–20 YAŞ ────────────────────────────────────────────
                userAge in 13..20 -> {
                    if (type == "times") {
                        // 8 farklı strateji — tekrar çok azalır
                        val strateji = Random.nextInt(8)
                        var n1_val = 0
                        var n2_val = 0
                        when (strateji) {
                            0 -> {
                                n1_val = 11; n2_val = Random.nextInt(10, 30)
                                hintText = "💡 11 Sihri: rakamları ayır, toplamı ortaya yaz!"
                                explanationText = "11 × $n2_val = ${11 * n2_val}"
                            }
                            1 -> {
                                n1_val = Random.nextInt(5, 20) * 2; n2_val = 5
                                hintText = "💡 × 5: Sayıyı 2'ye böl, 10 ile çarp!"
                                explanationText = "$n1_val × 5 = ${n1_val * 5}"
                            }
                            2 -> {
                                n1_val = 9; n2_val = Random.nextInt(10, 25)
                                hintText = "💡 × 9: 10 ile çarp, bir çıkar!"
                                explanationText = "9 × $n2_val = ${9 * n2_val}"
                            }
                            3 -> {
                                n1_val = 15; n2_val = Random.nextInt(4, 15) * 2
                                hintText = "💡 × 15: sayının yarısını ekle, 10 ile çarp!"
                                explanationText = "15 × $n2_val = ${15 * n2_val}"
                            }
                            4 -> {
                                n1_val = Random.nextInt(12, 20); n2_val = Random.nextInt(12, 20)
                                hintText = "💡 İkili çarpma: FOIL yöntemi!"
                                explanationText = "$n1_val × $n2_val = ${n1_val * n2_val}"
                            }
                            5 -> {
                                n1_val = 25; n2_val = Random.nextInt(3, 12) * 4
                                hintText = "💡 × 25: 4'e böl, 100 ile çarp!"
                                explanationText = "25 × $n2_val = ${25 * n2_val}"
                            }
                            6 -> {
                                n1_val = Random.nextInt(11, 20); n2_val = 8
                                hintText = "💡 × 8: 3 kez ikiye katla!"
                                explanationText = "$n1_val × 8 = ${n1_val * 8}"
                            }
                            else -> {
                                n1_val = Random.nextInt(10, 25); n2_val = Random.nextInt(10, 25)
                                hintText = "💡 Parçala ve çarp!"
                                explanationText = "$n1_val × $n2_val = ${n1_val * n2_val}"
                            }
                        }
                        n1_val_global = n1_val
                        correctAnswer = n1_val * n2_val
                        questionText = "$n1_val × $n2_val = ?"
                    } else {
                        val strateji = Random.nextInt(4)
                        val (n1, n2) = when (strateji) {
                            0 -> Pair(Random.nextInt(100, 500), Random.nextInt(100, 500))
                            1 -> Pair(Random.nextInt(50, 300), Random.nextInt(200, 600))
                            2 -> Pair(Random.nextInt(150, 450), Random.nextInt(150, 450))
                            else -> Pair(Random.nextInt(80, 350), Random.nextInt(80, 350))
                        }
                        correctAnswer = n1 + n2
                        questionText = "$n1 + $n2 = ?"
                        hintText = "💡 Basamakları grupla!"
                        explanationText = "$n1 + $n2 = $correctAnswer"
                    }
                }

                // ── 20+ YAŞ ──────────────────────────────────────────────
                else -> {
                    if (type == "times") {
                        val strateji = Random.nextInt(6)
                        var n1_val = 0
                        var n2_val = 0
                        when (strateji) {
                            0 -> {
                                n1_val = 25; n2_val = Random.nextInt(4, 20) * 4
                                hintText = "💡 × 25: 4'e böl, 100 ile çarp!"
                                explanationText = "25 × $n2_val = ${25 * n2_val}"
                            }
                            1 -> {
                                n1_val = 50; n2_val = Random.nextInt(6, 25)
                                hintText = "💡 × 50: yarısını al, 100 ile çarp!"
                                explanationText = "50 × $n2_val = ${50 * n2_val}"
                            }
                            2 -> {
                                n1_val = Random.nextInt(20, 55); n2_val = Random.nextInt(11, 20)
                                hintText = "💡 Parçala ve çarp!"
                                explanationText = "$n1_val × $n2_val = ${n1_val * n2_val}"
                            }
                            3 -> {
                                n1_val = Random.nextInt(15, 45); n2_val = Random.nextInt(15, 45)
                                hintText = "💡 FOIL ya da kare farkı kullan!"
                                explanationText = "$n1_val × $n2_val = ${n1_val * n2_val}"
                            }
                            4 -> {
                                n1_val = 125; n2_val = Random.nextInt(2, 9) * 8
                                hintText = "💡 × 125: 8'e böl, 1000 ile çarp!"
                                explanationText = "125 × $n2_val = ${125 * n2_val}"
                            }
                            else -> {
                                n1_val = Random.nextInt(30, 70); n2_val = Random.nextInt(20, 50)
                                hintText = "💡 Zihinden hesapla!"
                                explanationText = "$n1_val × $n2_val = ${n1_val * n2_val}"
                            }
                        }
                        n1_val_global = n1_val
                        correctAnswer = n1_val * n2_val
                        questionText = "$n1_val × $n2_val = ?"
                    } else {
                        val strateji = Random.nextInt(4)
                        val (n1, n2) = when (strateji) {
                            0 -> Pair(Random.nextInt(300, 950), Random.nextInt(300, 950))
                            1 -> Pair(Random.nextInt(500, 1500), Random.nextInt(200, 800))
                            2 -> Pair(Random.nextInt(400, 900), Random.nextInt(400, 900))
                            else -> Pair(Random.nextInt(250, 750), Random.nextInt(250, 750))
                        }
                        correctAnswer = n1 + n2
                        questionText = "$n1 + $n2 = ?"
                        hintText = "💡 1000'e yuvarlayarak hesapla!"
                        explanationText = "$n1 + $n2 = $correctAnswer"
                    }
                }
            }

            // Yanlış şıklar — doğru cevaba göre akıllı sapma
            val secenekler = mutableSetOf<Int>()
            secenekler.add(correctAnswer)

            val sapmaBoyutu = when {
                correctAnswer < 20  -> listOf(1, 2, 3)
                correctAnswer < 100 -> listOf(5, 10, 15, 20)
                correctAnswer < 500 -> listOf(100, 200, 300, 100)
                else                -> listOf(50, 100, 200, 500)
            }

            var deneme = 0
            while (secenekler.size < 3 && deneme < 30) {
                deneme++
                val carpan = if (Random.nextBoolean()) 1 else -1
                val sapma  = sapmaBoyutu.random()
                val yanlis = correctAnswer + (sapma * carpan)
                if (yanlis > 0 && yanlis != correctAnswer) {
                    secenekler.add(yanlis)
                }
            }

            // Fallback: gerçekten bulunamazsa
            while (secenekler.size < 3) {
                val yanlis = correctAnswer + Random.nextInt(1, 10) * if (Random.nextBoolean()) 1 else -1
                if (yanlis > 0 && yanlis != correctAnswer) secenekler.add(yanlis)
            }

            val karistirilmis = secenekler.toList().shuffled()
            return Question(
                text         = questionText,
                options      = karistirilmis,
                correctIndex = karistirilmis.indexOf(correctAnswer),
                hint         = hintText,
                explanation  = explanationText
            )
        }

        /**
         * Soru geçmişini temizler.
         * Oyun sıfırlandığında çağrılmalı.
         */
        fun gecmisiTemizle() {
            soruGecmisi.clear()
        }
    }
}