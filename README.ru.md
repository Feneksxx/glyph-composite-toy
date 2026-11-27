<div align="center">

<img src="docs/hero.png" width="320" alt="Glyph Composite на Glyph Matrix Phone (3): часы, заряд, визуалайзер и кольцо уведомления">

<h1>Glyph Composite</h1>

<p><b>Часы, заряд, музыка и уведомления на одном экране Glyph Matrix.</b><br>Glyph Toy для Nothing Phone (3).</p>

<p>
  <a href="https://github.com/Feneksxx/glyph-composite-toy/releases/latest"><img src="https://img.shields.io/badge/версия-2.0-ffffff?style=flat-square&labelColor=000000" alt="Версия"></a>
  <a href="#требования"><img src="https://img.shields.io/badge/Android-14%2B-ffffff?style=flat-square&labelColor=000000&logo=android&logoColor=white" alt="Android 14+"></a>
  <a href="#требования"><img src="https://img.shields.io/badge/Nothing-Phone%20%283%29-ffffff?style=flat-square&labelColor=000000" alt="Nothing Phone (3)"></a>
  <a href="#сборка-из-исходников"><img src="https://img.shields.io/badge/Java-17-ffffff?style=flat-square&labelColor=000000&logo=openjdk&logoColor=white" alt="Java 17"></a>
  <a href="#лицензия"><img src="https://img.shields.io/badge/license-MIT-ffffff?style=flat-square&labelColor=000000" alt="MIT License"></a>
</p>

<p><a href="https://github.com/Feneksxx/glyph-composite-toy/releases/latest"><b>Скачать APK</b></a> · <a href="#возможности">Возможности</a> · <a href="#установка">Установка</a> · <a href="#сборка-из-исходников">Сборка</a> · <a href="README.md">English</a></p>

</div>

---

Стандартные Glyph Toys показывают что-то одно. Glyph Composite собирает всё на одном экране. Время всегда в центре, музыка играет внизу. Зарядка и уведомления появляются только когда нужны, так что матрицу легко прочитать с одного взгляда, и при этом она живая.

> Все картинки на этой странице отрисованы собственным рендерером приложения, тем же кодом, что управляет светодиодами на спинке телефона.

## Возможности

### Часы

Три точечных шрифта, формат 12/24 ч или системный, мигающее двоеточие по желанию.

<table>
  <tr>
    <td align="center"><img src="docs/font-dot.png" width="180" alt="Шрифт «Точечный»"><br><sub><b>Точечный</b> · стоит изначально</sub></td>
    <td align="center"><img src="docs/font-default.png" width="180" alt="Шрифт «По умолчанию»"><br><sub><b>По умолчанию</b></sub></td>
    <td align="center"><img src="docs/font-grid.png" width="180" alt="Шрифт «Сетка»"><br><sub><b>Сетка</b></sub></td>
  </tr>
</table>

### Заряд и зарядка

Раскладка меняется вместе с состоянием питания. Без зарядки: большие часы с тонкой полоской заряда или маленькие часы со значком батареи. На зарядке: компактная полоска с бегущим бликом или полный значок батареи.

<table>
  <tr>
    <td align="center"><img src="docs/small-clock.png" width="180" alt="Маленькие часы и значок батареи"><br><sub>Маленькие часы + значок батареи</sub></td>
    <td align="center"><img src="docs/charging-compact.png" width="180" alt="Зарядка: компактная полоска"><br><sub>Зарядка: компактная полоска</sub></td>
    <td align="center"><img src="docs/charging-full.png" width="180" alt="Зарядка: значок батареи"><br><sub>Зарядка: значок батареи</sub></td>
  </tr>
</table>

### Музыка

Пока что-то играет, по нижнему краю двигается визуалайзер. Есть два стиля и регулировка скорости, а показывать его можно при включённом экране, при выключенном или в обоих случаях. При смене громкости ненадолго появляется шкала уровня.

<table>
  <tr>
    <td align="center"><img src="docs/visualizer-wave.png" width="180" alt="Визуалайзер: Волна"><br><sub>Визуалайзер: <b>Волна</b></sub></td>
    <td align="center"><img src="docs/visualizer-pulse.png" width="180" alt="Визуалайзер: Пульс"><br><sub>Визуалайзер: <b>Пульс</b></sub></td>
    <td align="center"><img src="docs/volume.png" width="180" alt="Уровень громкости"><br><sub>Уровень громкости</sub></td>
  </tr>
</table>

### Уведомления

При новом уведомлении около 10 секунд играет анимация, потом над часами остаётся тихая точка. Анимаций **12**:

<table>
  <tr>
    <td align="center"><img src="docs/notif-00.png" width="150" alt="Дышащий круг"><br><sub>Дышащий круг</sub></td>
    <td align="center"><img src="docs/notif-01.png" width="150" alt="Радиальный импульс"><br><sub>Радиальный импульс</sub></td>
    <td align="center"><img src="docs/notif-02.png" width="150" alt="Орбита"><br><sub>Орбита</sub></td>
    <td align="center"><img src="docs/notif-03.png" width="150" alt="Спираль"><br><sub>Спираль</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/notif-04.png" width="150" alt="Диагональная волна"><br><sub>Диагональная волна</sub></td>
    <td align="center"><img src="docs/notif-05.png" width="150" alt="Шахматка"><br><sub>Шахматка</sub></td>
    <td align="center"><img src="docs/notif-06.png" width="150" alt="Восьмёрка"><br><sub>Восьмёрка</sub></td>
    <td align="center"><img src="docs/notif-11.png" width="150" alt="Сердце"><br><sub>Сердце</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/notif-07.png" width="150" alt="Кольцо: вращение"><br><sub>Кольцо: вращение</sub></td>
    <td align="center"><img src="docs/notif-08.png" width="150" alt="Кольцо: пульс"><br><sub>Кольцо: пульс</sub></td>
    <td align="center"><img src="docs/notif-09.png" width="150" alt="Кольцо: бегущие огни"><br><sub>Кольцо: бегущие огни</sub></td>
    <td align="center"><img src="docs/notif-10.png" width="150" alt="Кольцо: заполнение"><br><sub>Кольцо: заполнение</sub></td>
  </tr>
</table>

У анимаций **Кольцо** и **Сердце** есть дополнительные настройки:

- **Сглаживание**: *мягкое* рисует линию со свечением, *чёткое* — линию в один пиксель со шлейфом яркости.
- **Инверсия при наложении**: там, где анимация проходит по другим пикселям, светлое гаснет, а тёмное загорается.
- **Читаемые часы**: анимация проходит за цифрами, а не прорезает их.

Можно выбрать, от каких приложений срабатывает матрица (с поиском и кнопками «Включить все» / «Выключить все»). По желанию в режиме «Не беспокоить» остаётся тихая точка без вспышки.

### Долгое нажатие кнопки Glyph

<img src="docs/status.png" width="150" align="right" alt="Заряд в процентах и дата">

На долгое нажатие кнопки Glyph назначается одно действие:

- Показать заряд в % и дату на 4 секунды
- Скрыть точку уведомления
- Включить/выключить визуалайзер
- Переключить профиль яркости

<br clear="right">

### Яркость и остальное

- **Профили яркости**: *Минимал*, *Nothing* и *Яркий*. Или точная настройка каждого элемента (часы, музыка, громкость, батарея, уведомления, вспышка) поверх общей яркости.
- **Always-on**: игрушка поддерживает AOD и может оставаться на матрице при выключенном экране.
- **Живое превью** в приложении для каждой настройки. Его можно транслировать на настоящую матрицу на спинке телефона, пока настраиваешь.
- **Русский и английский** интерфейс: по системе или вручную.
- **Полностью офлайн**: приложение не запрашивает доступ в интернет.

## Требования

- **Nothing Phone (3)** с поддержкой Glyph Toys
- **Android 14** или новее (API 34+)

## Установка

1. Скачай последний APK в [**Releases**](https://github.com/Feneksxx/glyph-composite-toy/releases/latest) и установи его.
2. Открой **Glyph Composite** и нажми **Разрешить уведомления**. Доступ к уведомлениям нужен, чтобы матрица реагировала на уведомления и музыку.
3. Нажми **Открыть Glyph Toys** и добавь **Glyph Composite** в активные игрушки.
4. Переключись на неё кнопкой Glyph. Дальше всё настраивается в приложении, изменения сразу видны на матрице.

### Разрешения

| Разрешение | Зачем |
|---|---|
| `com.nothing.ketchum.permission.ENABLE` | Управление Glyph Matrix через Nothing SDK |
| Доступ к уведомлениям | Реакция на новые уведомления и определение играющей музыки (выдаётся вручную в настройках системы) |
| `QUERY_ALL_PACKAGES` | Список установленных приложений в выборе приложений для уведомлений |
| `WAKE_LOCK` | Плавная анимация уведомления в течение ~10 секунд |

## Сборка из исходников

Нужен Android Studio (или JDK 17+ и Android SDK, platform 35).

1. Склонируй репозиторий:
   ```bash
   git clone https://github.com/Feneksxx/glyph-composite-toy.git
   cd glyph-composite-toy
   ```
2. Скачай `glyph-matrix-sdk-1.0.aar` из [GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit) и положи его в `app/libs/`. SDK в репозитории не распространяется.
3. Собери:
   ```bash
   ./gradlew assembleDebug
   ```
   APK появится в `app/build/outputs/apk/debug/`.

### Структура проекта

```
app/src/main/java/com/feneksxx/glyphcomposite/
├── CompositeGlyphToyService.java   Сервис Glyph Toy: состояние, тайминги, вывод в SDK
├── GlyphCompositeRenderer.java     Рендерер кадра 25×25 (общий для матрицы и превью)
├── GlyphOverlayAnimations.java     Анимации уведомлений «Кольцо» и «Сердце»
├── GlyphFontTables.java            Шрифты часов и форматирование времени
├── Phone3LedLayout.java            Карта 489 реальных светодиодов матрицы Phone (3)
├── GlyphNotificationListener.java  Слушатель уведомлений с фильтром по приложениям
├── GlyphNotificationState.java     Активные уведомления и состояние тихой точки
├── GlyphSettings.java              Модель настроек, профили, миграции
├── GlyphPreviewRenderer.java       Симуляция сцен для превью в приложении
├── GlyphMatrixView.java            Виджет превью матрицы на экране
└── MainActivity.java               Интерфейс настроек
```

## Что нового в 2.0

- **Пять новых анимаций уведомлений**: Кольцо (вращение, пульс, бегущие огни, заполнение) и Сердце, с настройками сглаживания, инверсии и защиты часов.
- **Долгое нажатие кнопки Glyph** с четырьмя действиями на выбор, включая показ заряда в % и даты.
- **Настройки часов**: формат 12/24 ч или системный, мигающее двоеточие.
- **Раскладки при зарядке**: компактная полоска с бегущим бликом или полный значок батареи.
- **Тихий режим в «Не беспокоить»**: точка остаётся, вспышки нет.
- **Живое превью** для каждой настройки и трансляция на настоящую матрицу.
- **Единый рендерер** для матрицы и превью в приложении, поэтому они всегда совпадают.
- **Адаптивная иконка** с поддержкой тематических иконок.
- **Английский по умолчанию**, полный русский перевод.
- Сборка легче: убрана неиспользуемая зависимость AndroidX.

## Лицензия

Glyph Composite распространяется по [лицензии MIT](LICENSE).

Glyph Matrix SDK (`glyph-matrix-sdk-1.0.aar`) принадлежит Nothing Technology Limited. Он не входит в этот репозиторий, и эта лицензия на него не распространяется.

## Авторы

Автор — [Feneksxx](https://github.com/Feneksxx). Сделано на основе [Nothing GlyphMatrix Developer Kit](https://github.com/Nothing-Developer-Programme/GlyphMatrix-Developer-Kit).

<sub>Независимый проект, не связан с Nothing Technology Limited и не одобрен ею.</sub>
