<h1 align="center">☾ Vetmos</h1>

<p align="center">
  <strong>Клиентский мод для Minecraft Java 1.21.7</strong><br>
  Настройте прицел, эффекты ударов и HUD прямо в игре. Сохраните свой стиль для каждого сервера.
</p>

<p align="center">
  <a href="https://github.com/qan4ur/vetmos/releases/download/v1.5.0/vetmos-1.5.0%2B1.21.7.jar"><strong>↓ Скачать Vetmos 1.5.0</strong></a>
  &nbsp; · &nbsp; <a href="#установка">Установка</a>
  &nbsp; · &nbsp; <a href="docs/guide.md">57 модулей и команды</a>
  &nbsp; · &nbsp; <a href="https://github.com/qan4ur/vetmos/releases/tag/v1.5.0">Что нового</a>
</p>

[![Профиль Eclipse в Vetmos. Настройка частиц удара прямо в меню](docs/gallery/eclipse.png)](docs/gallery/eclipse.png)

<p align="center"><b>Fabric</b> &nbsp; · &nbsp; Java 21 &nbsp; · &nbsp; Только на клиенте &nbsp; · &nbsp; RU / EN</p>

## Установка

1. Установите [Fabric Loader](https://fabricmc.net/use/installer/) версии **0.16.14** или новее для **Minecraft 1.21.7**.
2. Скачайте [Fabric API для 1.21.7](https://modrinth.com/mod/fabric-api/versions?g=1.21.7) и [Vetmos 1.5.0](https://github.com/qan4ur/vetmos/releases/download/v1.5.0/vetmos-1.5.0%2B1.21.7.jar). Положите оба JAR в папку `mods` своего игрового профиля. При обновлении замените старый JAR Vetmos.
3. Запустите игру через Fabric и войдите в мир. Нажмите <kbd>Правый Ctrl</kbd>, чтобы открыть меню.

> **Попробуйте сразу.** Выберите **Eclipse** в верхней панели, откройте **Бой → Частицы удара** и переключитесь с «Удара» на «Крит». Осколки сменятся звёздами. Щёлкните по образцу, чтобы увеличить его, и нажмите <kbd>Esc</kbd> для возврата.

## В игре

<table>
  <tr>
    <td width="50%" valign="top">
      <a href="docs/gallery/graphite.png"><img src="docs/gallery/graphite.png" width="100%" alt="Профиль Graphite с инфопанелью над замёрзшим озером"></a>
      <br><b>Graphite</b><br>FPS, пинг и время в одну строку. В инфопанель можно добавить биом, скорость и координаты.
    </td>
    <td width="50%" valign="top">
      <a href="docs/gallery/editor.png"><img src="docs/gallery/editor.png" width="100%" alt="Сетка редактора HUD с панелями цели и прочности брони"></a>
      <br><b>Редактор HUD</b><br>Передвигайте панели мышью, меняйте масштаб колесом и проверяйте раскладку без сетки клавишей P.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <a href="docs/gallery/target.png"><img src="docs/gallery/target.png" width="100%" alt="Карточка противника с полосой здоровья и снаряжением"></a>
      <br><b>Таргет HUD</b><br>Выберите стиль карточки и нажмите «Получить урон», чтобы проверить анимацию полосы здоровья.
    </td>
    <td width="50%" valign="top">
      <a href="docs/gallery/totem.png"><img src="docs/gallery/totem.png" width="100%" alt="Предпросмотр анимации срабатывания тотема"></a>
      <br><b>Анимация тотема</b><br>Подберите размер и положение тотема, затем настройте частицы во вкладке рядом.
    </td>
  </tr>
</table>

## Выберите профиль

Наведите курсор на название профиля, чтобы увидеть расположение панелей до переключения.

| Профиль | Что включено |
| --- | --- |
| **Eclipse** | Осколки при ударе, звёзды при крите, подсветка цели, анимация тотема и свой хотбар |
| **Graphite** | Инфопанель, метки, след движения, пыль в воздухе и кольцо приземления |
| **Чистый PvP** | Прицел, панель цели, броня, зум и частицы удара |
| **Минимум HUD** | Прицел и FPS |

Для привязки выбранного профиля к серверу введите в чате `.profile server`. Снять привязку можно командой `.profile unbind`. Профили хранятся в `vetmos/profiles/` внутри папки игры. Обмен конфигурациями временно отключён.

## Под рукой

| Действие | Управление |
| --- | --- |
| Найти модуль или настройку | Поиск вверху меню. Нажмите ☆, чтобы закрепить модуль в «Избранном» |
| Выровнять панели HUD | <kbd>Shift</kbd> + ЛКМ для выбора группы, затем <kbd>H</kbd> в строку или <kbd>V</kbd> в столбец |
| Закрепить панель HUD или отменить правку | Наведите курсор и нажмите <kbd>L</kbd>. Для отмены используйте <kbd>Ctrl</kbd> + <kbd>Z</kbd> |
| Найти сообщение | <kbd>Ctrl</kbd> + <kbd>F</kbd> в открытом чате при включённом модуле «Чат» |
| Отметить точку | Введите `.mark 124 68 -320 Портал` или нажмите ◇ у координат в чате |
| Отсортировать сундук | Включите «Сортировку», наведите курсор на слоты сундука и нажмите <kbd>R</kbd> |

Перед использованием сортировки, быстрого перекладывания и макросов проверьте правила сервера. Макросы могут отправлять сообщения и команды от вашего имени.

**[Открыть справочник модулей и команд →](docs/guide.md)**

<details>
<summary><b>Сборка из исходников и проверка</b></summary>

Нужна JDK 21. В корне репозитория запустите Gradle Wrapper.

| Задача | Windows | Linux и macOS |
| --- | --- | --- |
| Собрать JAR | `.\gradlew.bat build` | `sh ./gradlew build` |
| Проверить мод в тестовом мире | `.\gradlew.bat runClientGameTest` | `sh ./gradlew runClientGameTest` |

Готовый мод появится в `build/libs/`. Игровой тест создаёт отдельный мир и сохраняет скриншоты в `build/run/clientGameTest/screenshots/`.

</details>

---

<p align="center">
  <a href="https://github.com/qan4ur/vetmos/issues">Сообщить об ошибке</a>
  &nbsp; · &nbsp; <a href="LICENSE">MIT © qan4ur</a>
  &nbsp; · &nbsp; <a href="FONT-LICENSE-OFL.txt">Fira Sans · SIL OFL</a>
</p>
