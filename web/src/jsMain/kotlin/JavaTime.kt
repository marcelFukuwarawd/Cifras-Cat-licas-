package java.time

class DiaDaSemana(val value: Int)

/** Só o que o calendário litúrgico usa. */
class LocalDate private constructor(val year: Int, val monthValue: Int, val dayOfMonth: Int) {
    fun toEpochDay(): Long = (kotlin.js.Date.UTC(year, monthValue - 1, dayOfMonth) / 86_400_000).toLong()
    val dayOfWeek: DiaDaSemana get() = DiaDaSemana((toEpochDay() + 3).mod(7) + 1)
    companion object { fun of(a: Int, m: Int, d: Int) = LocalDate(a, m, d) }
}
