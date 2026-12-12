package com.example.btchess

import java.util.Locale

/**
 * Переводы интерфейса. Ключ — русский текст, значения — украинский, английский,
 * немецкий и испанский. Чтобы добавить язык, добавьте его в CODES/NAMES и в каждую
 * строку таблицы (порядок: uk, en, de, es, ...).
 */
object Lang {

    val CODES = arrayOf("ru", "uk", "en", "de", "es")
    val NAMES = arrayOf("Русский", "Українська", "English", "Deutsch", "Español")

    var index = 0

    private val map = HashMap<String, Array<String>>()

    fun tr(s: String): String {
        if (index == 0) return s
        val row = map[s] ?: return s
        return row[index - 1]
    }

    fun systemDefault(): Int {
        return when (Locale.getDefault().language) {
            "ru" -> 0
            "uk" -> 1
            "de" -> 3
            "es" -> 4
            else -> 2
        }
    }

    private fun a(ru: String, uk: String, en: String, de: String, es: String) {
        map[ru] = arrayOf(uk, en, de, es)
    }

    init {
        // ---------- меню ----------
        a("Шахматы BT", "Шахи BT", "Chess BT", "Schach BT", "Ajedrez BT")
        a("Играй по Bluetooth — без интернета", "Грай по Bluetooth — без інтернету", "Play over Bluetooth — no internet needed", "Spiele per Bluetooth — ohne Internet", "Juega por Bluetooth — sin internet")
        a("ИГРА ПО BLUETOOTH", "ГРА ПО BLUETOOTH", "PLAY OVER BLUETOOTH", "SPIEL PER BLUETOOTH", "JUEGO POR BLUETOOTH")
        a("Создать игру", "Створити гру", "Create game", "Spiel erstellen", "Crear partida")
        a("Вы играете белыми", "Ви граєте білими", "You play White", "Du spielst Weiß", "Juegas con blancas")
        a("Подключиться", "Підключитися", "Join game", "Beitreten", "Unirse")
        a("Выбрать телефон соперника", "Обрати телефон суперника", "Choose your opponent's phone", "Handy des Gegners wählen", "Elegir el móvil del rival")
        a("Сначала спарьте телефоны в настройках Bluetooth", "Спочатку створіть пару телефонів у налаштуваннях Bluetooth", "First pair the phones in Bluetooth settings", "Koppeln Sie zuerst die Handys in den Bluetooth-Einstellungen", "Primero vincula los móviles en los ajustes de Bluetooth")
        a("ДРУГИЕ РЕЖИМЫ", "ІНШІ РЕЖИМИ", "OTHER MODES", "WEITERE MODI", "OTROS MODOS")
        a("Игра с компьютером", "Гра з комп'ютером", "Play vs computer", "Gegen den Computer", "Jugar contra el ordenador")
        a("Три уровня сложности", "Три рівні складності", "Three difficulty levels", "Drei Schwierigkeitsstufen", "Tres niveles de dificultad")
        a("Вдвоём на одном телефоне", "Удвох на одному телефоні", "Two players, one phone", "Zu zweit an einem Handy", "Dos jugadores, un móvil")
        a("По очереди на одном экране", "По черзі на одному екрані", "Take turns on one screen", "Abwechselnd auf einem Bildschirm", "Por turnos en una pantalla")
        a("НАСТРОЙКИ", "НАЛАШТУВАННЯ", "SETTINGS", "EINSTELLUNGEN", "AJUSTES")
        a("Тема", "Тема", "Theme", "Design", "Tema")
        a("Звук", "Звук", "Sound", "Ton", "Sonido")
        a("Язык", "Мова", "Language", "Sprache", "Idioma")
        a("Живой анализ", "Живий аналіз", "Live analysis", "Live-Analyse", "Análisis en vivo")
        a("Bluetooth", "Bluetooth", "Bluetooth", "Bluetooth", "Bluetooth")
        a("настройки", "налаштування", "settings", "Einstellungen", "ajustes")
        a("вкл", "увімк.", "on", "an", "sí")
        a("выкл", "вимк.", "off", "aus", "no")
        a("Живой анализ сразу показывает, хороший или плохой ход вы сделали", "Живий аналіз одразу показує, добрий чи поганий хід ви зробили", "Live analysis instantly shows whether your move was good or bad", "Die Live-Analyse zeigt sofort, ob Ihr Zug gut oder schlecht war", "El análisis en vivo muestra al instante si tu jugada fue buena o mala")
        a("Фигуры", "Фігури", "Pieces", "Figuren", "Piezas")
        a("Зелёная", "Зелена", "Green", "Grün", "Verde")
        a("Коричневая", "Коричнева", "Brown", "Braun", "Marrón")
        a("Синяя", "Синя", "Blue", "Blau", "Azul")
        a("Фиолетовая", "Фіолетова", "Purple", "Lila", "Morada")
        a("Серая", "Сіра", "Gray", "Grau", "Gris")

        // ---------- запуск игры ----------
        a("Контроль времени", "Контроль часу", "Time control", "Bedenkzeit", "Control de tiempo")
        a("Без часов", "Без годинника", "No clock", "Ohne Uhr", "Sin reloj")
        a("мин", "хв", "min", "Min.", "min")
        a("Включите Bluetooth", "Увімкніть Bluetooth", "Turn on Bluetooth", "Bluetooth einschalten", "Activa el Bluetooth")
        a("Нужно разрешение на Bluetooth", "Потрібен дозвіл на Bluetooth", "Bluetooth permission is required", "Bluetooth-Berechtigung erforderlich", "Se necesita permiso de Bluetooth")
        a("Ждём соперника…", "Чекаємо суперника…", "Waiting for opponent…", "Warte auf Gegner…", "Esperando al rival…")
        a("Подключаемся…", "Підключаємося…", "Connecting…", "Verbinde…", "Conectando…")
        a("Подключено", "Підключено", "Connected", "Verbunden", "Conectado")
        a("Связь потеряна", "Зв'язок втрачено", "Connection lost", "Verbindung verloren", "Conexión perdida")
        a("Не удалось подключиться. На втором телефоне должна быть нажата «Создать игру».", "Не вдалося підключитися. На другому телефоні має бути натиснуто «Створити гру».", "Could not connect. The other phone must tap “Create game”.", "Verbindung fehlgeschlagen. Auf dem anderen Handy muss „Spiel erstellen“ gedrückt sein.", "No se pudo conectar. En el otro móvil hay que pulsar «Crear partida».")
        a("Ошибка соединения", "Помилка з'єднання", "Connection error", "Verbindungsfehler", "Error de conexión")
        a("Выберите телефон соперника", "Оберіть телефон суперника", "Choose your opponent's phone", "Handy des Gegners wählen", "Elige el móvil del rival")
        a("Уровень компьютера", "Рівень комп'ютера", "Computer level", "Computerstärke", "Nivel del ordenador")
        a("Лёгкий", "Легкий", "Easy", "Leicht", "Fácil")
        a("Средний", "Середній", "Medium", "Mittel", "Medio")
        a("Сложный", "Складний", "Hard", "Schwer", "Difícil")
        a("Ваш цвет", "Ваш колір", "Your color", "Ihre Farbe", "Tu color")
        a("Белые", "Білі", "White", "Weiß", "Blancas")
        a("Чёрные", "Чорні", "Black", "Schwarz", "Negras")
        a("Случайно", "Випадково", "Random", "Zufällig", "Aleatorio")

        // ---------- партия ----------
        a("Вы", "Ви", "You", "Sie", "Tú")
        a("Компьютер", "Комп'ютер", "Computer", "Computer", "Ordenador")
        a("Соперник", "Суперник", "Opponent", "Gegner", "Rival")
        a("Параметры", "Параметри", "Options", "Optionen", "Opciones")
        a("Сдаться", "Здатися", "Resign", "Aufgeben", "Rendirse")
        a("Подсказка", "Підказка", "Hint", "Tipp", "Pista")
        a("Чат", "Чат", "Chat", "Chat", "Chat")
        a("Отмена", "Скасувати", "Undo", "Zurück", "Deshacer")
        a("Итоги", "Підсумки", "Summary", "Ergebnis", "Resumen")
        a("Реванш", "Реванш", "Rematch", "Revanche", "Revancha")
        a("Ходов пока нет", "Ходів поки немає", "No moves yet", "Noch keine Züge", "Aún no hay jugadas")
        a("Просмотр: ход %d из %d", "Перегляд: хід %d з %d", "Viewing: move %d of %d", "Ansicht: Zug %d von %d", "Viendo: jugada %d de %d")
        a("Компьютер думает…", "Комп'ютер думає…", "Computer is thinking…", "Computer denkt nach…", "El ordenador está pensando…")
        a("Ход белых", "Хід білих", "White to move", "Weiß am Zug", "Juegan blancas")
        a("Ход чёрных", "Хід чорних", "Black to move", "Schwarz am Zug", "Juegan negras")
        a("Ваш ход", "Ваш хід", "Your move", "Sie sind am Zug", "Tu turno")
        a("Ход соперника", "Хід суперника", "Opponent's move", "Gegner am Zug", "Turno del rival")
        a("Шах!", "Шах!", "Check!", "Schach!", "¡Jaque!")
        a("Думаю…", "Думаю…", "Thinking…", "Ich denke nach…", "Pensando…")
        a("Превращение пешки", "Перетворення пішака", "Pawn promotion", "Bauernumwandlung", "Promoción del peón")
        a("Ферзь", "Ферзь", "Queen", "Dame", "Dama")
        a("Ладья", "Тура", "Rook", "Turm", "Torre")
        a("Слон", "Слон", "Bishop", "Läufer", "Alfil")
        a("Конь", "Кінь", "Knight", "Springer", "Caballo")

        // ---------- конец партии ----------
        a("Партия окончена", "Партію закінчено", "Game over", "Partie beendet", "Partida terminada")
        a("Закрыть", "Закрити", "Close", "Schließen", "Cerrar")
        a("Анализ", "Аналіз", "Analysis", "Analyse", "Análisis")
        a("Мат", "Мат", "Checkmate", "Schachmatt", "Jaque mate")
        a("Пат", "Пат", "Stalemate", "Patt", "Tablas por ahogado")
        a("Недостаточно материала", "Недостатньо матеріалу", "Insufficient material", "Zu wenig Material", "Material insuficiente")
        a("Правило 50 ходов", "Правило 50 ходів", "50-move rule", "50-Züge-Regel", "Regla de los 50 movimientos")
        a("Троекратное повторение", "Триразове повторення", "Threefold repetition", "Dreifache Stellungswiederholung", "Triple repetición")
        a("Время вышло", "Час вичерпано", "Time is up", "Zeit abgelaufen", "Se acabó el tiempo")
        a("Сдача", "Здача", "Resignation", "Aufgabe", "Rendición")
        a("Соперник сдался", "Суперник здався", "Opponent resigned", "Gegner hat aufgegeben", "El rival se rindió")
        a("Ничья по согласию", "Нічия за згодою", "Draw by agreement", "Remis durch Einigung", "Tablas por acuerdo")
        a("Ничья", "Нічия", "Draw", "Remis", "Tablas")
        a("Победили", "Перемогли", "Winner:", "Gewonnen haben", "Ganan")
        a("белые", "білі", "White", "Weiß", "las blancas")
        a("чёрные", "чорні", "Black", "Schwarz", "las negras")
        a("Вы выиграли!", "Ви виграли!", "You won!", "Sie haben gewonnen!", "¡Ganaste!")
        a("Вы проиграли", "Ви програли", "You lost", "Sie haben verloren", "Perdiste")
        a("Запрос на реванш отправлен", "Запит на реванш надіслано", "Rematch request sent", "Revanche-Anfrage gesendet", "Solicitud de revancha enviada")
        a("Нет связи с соперником", "Немає зв'язку із суперником", "No connection to opponent", "Keine Verbindung zum Gegner", "Sin conexión con el rival")
        a("Поделиться партией", "Поділитися партією", "Share game", "Partie teilen", "Compartir partida")
        a("Поделиться партией (PGN)", "Поділитися партією (PGN)", "Share game (PGN)", "Partie teilen (PGN)", "Compartir partida (PGN)")

        // ---------- диалоги ----------
        a("Сдаться?", "Здатися?", "Resign?", "Aufgeben?", "¿Rendirse?")
        a("Да", "Так", "Yes", "Ja", "Sí")
        a("Нет", "Ні", "No", "Nein", "No")
        a("Предложить ничью", "Запропонувати нічию", "Offer a draw", "Remis anbieten", "Ofrecer tablas")
        a("Предложение ничьей отправлено", "Пропозицію нічиї надіслано", "Draw offer sent", "Remisangebot gesendet", "Oferta de tablas enviada")
        a("Компьютер отказался от ничьей", "Комп'ютер відмовився від нічиї", "The computer declined the draw", "Der Computer lehnt das Remis ab", "El ordenador rechazó las tablas")
        a("Оба игрока согласны на ничью?", "Обидва гравці згодні на нічию?", "Do both players agree to a draw?", "Sind beide Spieler mit Remis einverstanden?", "¿Ambos jugadores aceptan tablas?")
        a("Запрос на отмену хода отправлен", "Запит на скасування ходу надіслано", "Undo request sent", "Anfrage zum Zurücknehmen gesendet", "Solicitud para deshacer enviada")
        a("Сообщение сопернику", "Повідомлення суперникові", "Message to opponent", "Nachricht an den Gegner", "Mensaje al rival")
        a("Отправить", "Надіслати", "Send", "Senden", "Enviar")
        a("Повернуть доску", "Повернути дошку", "Flip board", "Brett drehen", "Girar tablero")
        a("Анализ партии", "Аналіз партії", "Game analysis", "Partieanalyse", "Análisis de la partida")
        a("Выйти в меню", "Вийти в меню", "Back to menu", "Zurück zum Menü", "Volver al menú")
        a("Соперник предлагает ничью", "Суперник пропонує нічию", "Opponent offers a draw", "Der Gegner bietet Remis an", "El rival ofrece tablas")
        a("Принять", "Прийняти", "Accept", "Annehmen", "Aceptar")
        a("Отклонить", "Відхилити", "Decline", "Ablehnen", "Rechazar")
        a("Соперник отклонил ничью", "Суперник відхилив нічию", "Opponent declined the draw", "Der Gegner lehnt Remis ab", "El rival rechazó las tablas")
        a("Соперник просит отменить ход", "Суперник просить скасувати хід", "Opponent asks to undo a move", "Der Gegner bittet, einen Zug zurückzunehmen", "El rival pide deshacer una jugada")
        a("Разрешить", "Дозволити", "Allow", "Erlauben", "Permitir")
        a("Отказать", "Відмовити", "Refuse", "Ablehnen", "Denegar")
        a("Соперник отказал в отмене хода", "Суперник відмовив у скасуванні ходу", "Opponent refused to undo the move", "Der Gegner verweigert das Zurücknehmen", "El rival no permitió deshacer")
        a("Соперник предлагает реванш", "Суперник пропонує реванш", "Opponent offers a rematch", "Der Gegner bietet eine Revanche an", "El rival ofrece la revancha")
        a("Играть", "Грати", "Play", "Spielen", "Jugar")
        a("Соперник отказался от реванша", "Суперник відмовився від реваншу", "Opponent declined the rematch", "Der Gegner lehnt die Revanche ab", "El rival rechazó la revancha")

        // ---------- анализ партии ----------
        a("Слишком мало ходов для анализа", "Замало ходів для аналізу", "Too few moves to analyze", "Zu wenige Züge für eine Analyse", "Muy pocas jugadas para analizar")
        a("Анализируем партию…", "Аналізуємо партію…", "Analyzing the game…", "Partie wird analysiert…", "Analizando la partida…")
        a("Анализ ходов: %d из %d", "Аналіз ходів: %d з %d", "Analyzing moves: %d of %d", "Analysiere Züge: %d von %d", "Analizando jugadas: %d de %d")
        a("Точность", "Точність", "Accuracy", "Genauigkeit", "Precisión")
        a("Начать разбор", "Почати розбір", "Start review", "Überprüfung starten", "Empezar revisión")
        a("Лучше был ход", "Краще був хід", "Best was", "Besser war", "Mejor era")
        a("Невероятно", "Неймовірно", "Brilliant", "Brillant", "Brillante")
        a("Чудесно", "Чудово", "Great", "Großartig", "Genial")
        a("По теории", "За теорією", "Book", "Buchzug", "Teoría")
        a("Лучший", "Найкращий", "Best", "Bester Zug", "Mejor")
        a("Отлично", "Відмінно", "Excellent", "Ausgezeichnet", "Excelente")
        a("Хорошо", "Добре", "Good", "Gut", "Bueno")
        a("Неточность", "Неточність", "Inaccuracy", "Ungenauigkeit", "Imprecisión")
        a("Ошибка", "Помилка", "Mistake", "Fehler", "Error")
        a("Промах", "Хиба", "Miss", "Verpasst", "Oportunidad perdida")
        a("Грубая ошибка", "Груба помилка", "Blunder", "Patzer", "Error grave")
    }
}
