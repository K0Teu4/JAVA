package ru.csu.iit.master2026.oot.hw02legacy;

import java.time.LocalDate;

/**
 * Вещь, взятая напрокат.
 *
 * @param item             что взято, например «Палатка»
 * @param email            куда писать клиенту
 * @param due              последний день возврата
 * @param dailyFineKopecks штраф за день просрочки, в копейках
 * @param depositKopecks   залог, в копейках: штраф не бывает больше залога
 */
public record Rental(String item, String email, LocalDate due, long dailyFineKopecks, long depositKopecks) {
}
