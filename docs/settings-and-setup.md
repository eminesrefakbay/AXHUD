# Settings and setup

[Back to the README](../README.md) · The menu, the setup wizard, battery and aircraft profiles, how the app looks, and backups.

**On this page**

- [Menu and settings](#menu-and-settings)
- [Setup wizard](#setup-wizard)
- [Battery profiles (Li-ion / LiPo)](#battery-profiles-li-ion--lipo)
- [Aircraft profiles and packs](#aircraft-profiles-and-packs)
- [Backup of all settings](#backup-of-all-settings)
- [Looks: shapes, fonts, see-through panels, icons](#looks-shapes-fonts-see-through-panels-icons)
- [Fonts](#fonts)
- [Shapes](#shapes)
- [Chinese](#chinese)

## Menu and settings

The MENU button (three dashes, one above the other) opens an in-screen panel (not a popup window: a popup takes the keyboard focus and Android then
shows its navigation buttons). Dialogs are shown full-screen safe in the same way. The MENU button hides itself and comes back for a few seconds whenever you touch the screen (Settings can keep it
always visible), and it hides while a panel is open so it never covers a panel's own buttons. The menu holds only the daily items: **Sound rules**, **Mute speech** and **Settings**.
**Settings** holds the rest: the MENU button option, video (camera, rotate, fit or fill), speech (on/off, test),
the sound rules files, and the diagnostics (variables panel, test channels).

**Export / import of the sound rules:** Settings > Rules and backup > Sound rules > *Export sound rules to a file...* opens Android's
file picker and saves a plain text file (`ax12-sound-rules.txt`, rules with one comment line on top). *Import* reads
such a file, shows how many rules it has and any problems, and replaces your rules only after you confirm. The old
rules are kept: *Restore the rules from before the last import* swaps them back (press again to swap forward).
On a device without a file picker the file is written to the app's own folder and its path is shown.

## Setup wizard

A new user starts in a **setup wizard** instead of a wall of settings: one card in the middle of the screen, eight short pages, every page skippable. The video stays visible around the card. It opens on the first start and any time from **Settings > About > Run the setup wizard...**. If the screen is rebuilt in the middle (a language change does that), the wizard comes back on the same page.

1. **Welcome.** What the app is, that it only reads from the radio, and that it is an aid and not a safety system.
2. **Language.** The language of the screen and of the voice (they can differ), and a voice test.
3. **Check the picture.** A live line says whether the picture is coming in. Turn it until it is the right way up and choose fit or fill, while looking at it. If there is no picture, the page lists what to check: the HDMI cable, the goggles or video receiver, the camera permission.
4. **Check the radio link.** Shows when the radio data arrives (at once with the named port, about 12 seconds after the app opens in Automatic mode; this is the RadioMaster SDK and not an error), the link quality, the battery voltage and the GPS satellites.
5. **Your aircraft and battery.** The name, Li-ion or LiPo, the number of cells and the capacity. **Read it from the battery** guesses the cell count from the voltage (for example 25.0 V is 6 cells); a pack that is not full may read low, so check it. The answers make the battery profile and the pack and make them the active ones; a profile or pack with the same name is updated, not added twice.
6. **Find your arm switch.** Take the propellers off first. Put the switch in the DISARMED position and touch the first button, then in the ARMED position and touch the second. The channel that moved most (5 to 16) becomes the arm channel, with the thresholds at 75 % and 65 % of its travel (1750 and 1650 for a 1000 to 2000 switch). A switch that is lower when armed is reported with what to do (reverse the channel in the radio). The wizard only reads the radio: it does not arm anything.
7. **Announcements.** Speech on or off, and a test.
8. **All set.** A summary of the aircraft, the battery, the arm switch and the voice, and a short list for before the first flight.

The thinking is in `WizardLogic.java` (the pages, the cell guess, the profile and pack, the arm learning) and is tested on a PC by `WizardTests`; `SetupWizard.kt` is the screen.

## Battery profiles (Li-ion / LiPo)

A **battery profile** is a kind of pack: its cell count and its volts-per-cell limits (low warning, critical, full). Two are
there from the start (Li-ion 6S: 3.70 / 3.55 / 4.15, LiPo 6S: 3.85 / 3.70 / 4.15); you can edit them and add more
(*Settings > Aircraft and battery > Battery*). **One tap on the MENU's Battery item switches the profile**; the app says its name aloud, shows the
limits, and the pre-flight checklist carries the profile's name in its title, so you can check it before every flight.

Rules, warnings and checks can use:

* **`cell`**: volts per cell (battery volts divided by the active profile's cells). It only exists while a pack is connected
  (at least 2.5 V per cell), so rules about it stay silent when the flight controller runs from USB.
* **`$low`, `$crit`, `$full`**: the active profile's limits, used instead of a number:
  `cell < $low and cell >= $crit -> battery low`. In the rule editor the **$** button next to the value inserts one.

Switching the profile changes the numbers, **not the rules**. Rules with plain numbers (`vbat / 6 < 3.70`) keep working
as before. The starting rules, warnings and checks use the new names; an existing install keeps its own text until you
*Reset the rules / warning rules / checks to the defaults* (Settings).

## Aircraft profiles and packs

Each aircraft can have its own setup. *Settings > Aircraft and battery > Aircraft* (and the MENU's **Aircraft** item) switch between them; *Manage the
aircraft* adds one (a copy of the current setup, or the starting settings of a kind: **Quad, Plane or VTOL**), renames, changes the kind and deletes.
With more than one aircraft, its name shows on the video screen (top left); tap it to choose another one (not while armed). *Show the aircraft name on
the video screen* turns it off.

* **Per aircraft:** sound rules, warning rules, pre-flight checks, battery profiles and packs, return reserve, aux channel bars (names),
  stick mode and mapping, arm switch and current limit; **the kind** (Quad, Plane, VTOL), the 3D model, the FPV camera tilt, the horizon
  inversion and the reticle; and **which cards are on** (sticks, bars, warning bar, statistics, radar, check, chart, return reserve) with
  their opacity. The cards go with the layout switch below, so they stay as they are if you turn it off.
* **The kind of a new aircraft** sets its starting look: a Plane and a VTOL are drawn as a plane and their FPV camera looks along the nose; a
  Quad is drawn as a quad with the camera tilted up. The rules stay the general starting rules for every kind: a stall speed or a safe climb
  rate belongs to your aircraft, so the app does not guess it. Edit the rules once for each aircraft.
* **Shared by all:** the look of the app (colours, shape, night mode), language, speech language, camera and video settings, maps, logging, updates.
* Switching saves what you changed on the aircraft you leave and loads the other one; nothing is lost on the way. The screens are
  rebuilt for a moment. Your existing setup becomes the first aircraft, "My aircraft".
* The pre-flight checklist shows the aircraft and the pack under its title, so you see before arming that the right setup is loaded.
* The **full settings backup includes every aircraft**.

**Packs** are the named packs of an aircraft (*Settings > Aircraft and battery > Battery > Edit the packs*): a name, the battery profile it uses and its
capacity (for your records). With packs, the MENU's Battery item chooses the **pack** and the pack chooses the profile (Li-ion or
LiPo limits); the voice says the pack's name. With no packs it switches the profile directly, as before.

## Backup of all settings

*Settings > Rules and backup > Backup of all settings* writes **one text file with everything**: sound rules, warning rules, pre-flight checks,
overlays and their places, stick and channel-bar settings, arm detection, battery profiles, camera, language and update
channel. *Import* shows what the file contains, replaces the settings in it, and keeps the old ones: *Restore* swaps them
back (press again to swap forward). Only known settings with valid values are read, so a damaged or hand-edited file cannot
break the app. The sound rules also keep their own, smaller export. The file is a complete snapshot, so it is also the way to
move the setup to another radio.

## Looks: shapes, fonts, see-through panels, icons

* **Shapes.** Cards, tiles, rows, buttons and the warning bar take the shape style chosen in *Settings > Display > Shape* (see "Shapes"):
  the sleek look by default, or two cut corners, four cut corners, corner brackets, soft corners or plain rectangles. The stick boxes, the switches (a
  square thumb in a square track), the layout editor's frames and the big text pages stay plain rectangles. The radar is a square card;
  only its range rings stay round.
* **Settings rows: label and value.** A setting that cycles through values is one row: the label on the left, the value on the right
  in blue ("Size ... Medium"), instead of "Size: Medium (tap to change)". Rows are at least 48 dp tall, and long labels wrap, so German
  and Turkish fit.
* **The MENU is a full-screen grid of twelve tiles**, four columns and three rows, on a see-through backdrop so that the video stays visible behind it (Sound rules, Warning rules, Battery, Aircraft in the first row; Dashboard or Video, Map + video, Flight logs, Settings in the second; Find craft, Speech, Sunlight, Exit in the third; tap between the tiles, or Close, to leave it), each
  with an icon, a name and, where there is something to show, its state: Speech shows On or Off, Battery the pack in use, Aircraft the
  aircraft in use, in words and in a coloured bar along the bottom (green On, red Off, blue for the pack and aircraft). Speech and
  Battery keep the menu open when tapped, so the new state can be seen at once.
* **Connecting banner.** While the radio link comes up (at once with the named port, about 12 s in Automatic mode) a card at the top says "Connecting to the radio...
  7 s" and shows a strip that fills towards 12 s; after 20 s it says what to check (close the RadioMaster app, check that the radio is
  on). It goes when the radio answers.
* **HUD numbers** are set in Teko, a narrow bold face, drawn digit by digit in slots of equal width, so values do not jitter and take less
  room (see "Fonts").
* **Warning bar.** A thicker bar (48 dp) with a shape in front of the text, so it does not depend on colour alone: a triangle for
  critical, a diamond for warning, a circle for info. A critical warning breathes slowly (70 % to full) instead of blinking.
* **No-video screen.** A big camera-off icon, "No video", and one line saying what is wrong or what to check; the technical line stays
  small along the bottom.
* **Touch targets and spacing.** Everything you tap is at least 48 dp; spaces and sizes follow a 4/8 dp grid (a test checks the new
  screens). **Long text:** buttons wrap to two lines and then shrink (down to 11 sp) instead of being cut off; tiles, group headers
  and the warning bar do the same (Android 8 and newer, which is what the AX12 runs).
* **One motion rule.** Every fade and slide takes 150 to 250 ms (220 in, 160 out). Panels slide in from the right edge, the menu from
  the top, cards fade; a test checks that no animation uses its own time.
* **See-through menu and panels.** The MENU box and the backdrop of Settings, About and the rules let the video show through, so you
  can see that it is there while you change a setting. Rows, notes and text sit on darker blocks, so they stay readable over moving video.
  Dialogs stay nearly solid, because you type in them.
* **Exit.** The MENU ends with an **Exit** item (in a warning colour, below a divider). It asks first, then closes the app, removes it
  from the recent apps and releases the radio's serial port.
* **One look everywhere.** Every card (sticks, statistics, radar, checklist, charts) shares the same background, edge and colours, and
  so do the menu and the panels. Buttons take the shape style of the tiles, dialog buttons are written like every other button (not in capitals), and
  every dialog is dark with light blue buttons.
* **Capitals and spelling.** Every text starts with a capital letter (option values, column headings, error lines, hints, captions);
  no text is half in capitals and half not; one spelling (American) everywhere; one product name and one tagline on the splash and the
  About page. The all-capitals HUD labels (SPEED, READY, ...) are on purpose. A test checks all of this, in English, German and Turkish.
* **Settings are tabs, with a search.** *Settings* has a rail of nine tabs on the left (General, Aircraft and flight, Video and overlays,
  Dashboard, Antenna tracker, Flight logs, Rules and backup, System, Expert settings) and the rows of the open tab on the right. The search field in the
  title bar finds a setting by its words in every tab: capitals and accents do not matter ("istatistik" finds "İstatistik"), every word has to
  be in the label, and the results are the real rows, listed under their tab and heading, so a switch works right there. Tapping a tab
  clears the search. General opens first, and its first heading is written in four languages on purpose, so the language can always be found.
  The two Diagnostics groups of earlier versions are one section of System. **Expert settings** (last tab, with a warning) holds the test
  options: the radio serial link (port), the video latency lab, the variables panel and the test channels, with one button that puts them all back.
* **Icons** in the MENU and in the Settings groups. They are described in a small text file (`app/src/main/assets/icons.txt`), so they
  can be changed or extended without touching the code.
* **Soft fades.** Cards fade in and out instead of popping; the MENU fades in.
* **About page** (*Settings > About > About AX-HUD, licenses and thanks*): the license of the app, a link to the project, and every
  library and SDK inside the app with its license text, readable offline.

## Fonts

Text is set in **Manrope** (four weights), titles and the big numbers in **Teko**, a narrow techno face; both are open fonts (SIL OFL 1.1),
bundled in `app/src/main/assets/fonts` and credited in About. They were chosen by measuring: Teko is the most condensed of the futuristic
fonts that have Turkish and German letters, so a number such as `126.4` takes little room on a card.

* **Teko has no fixed-width digits** (its 1 is narrow), so the numbers of the cards are drawn **digit by digit in slots of the same width**:
  a speed or a time never shifts sideways while it counts. The text font has fixed-width digits of its own.
* **A typography scale:** card titles in capitals (in the language of the screen: a Turkish i becomes İ), letter-spaced and medium weight;
  headings semi-bold; labels medium; body regular; page titles in Teko, a fifth bigger because Teko looks small.
* **No hunting through the code:** one routine gives every text of a screen its font by its role, after a screen or a dialog is built, so
  new screens follow the scale by themselves. Monospace text (the report, the rules text) stays monospace.
* **Buttons** (the rules and settings buttons, the rows you tap) take the shape style of the tiles; a plain Android button is a flat
  rectangle with a shadow that no cut corner can follow.
* **If the font files cannot be loaded** the system fonts stay and nothing breaks (an event in the diagnostics says so). Chinese still uses the
  radio's own font.

## Shapes

*Settings > Display > Shape* (tap to cycle) chooses the shape of cards, tiles and rows; it is kept and is part of the settings backup.

* **Chamfer, two corners (the old default):** the top-left and bottom-right corners are cut at 45 degrees, as on aviation and sci-fi displays; it
  suits the narrow Teko numbers and costs the text no room.
* **Chamfer, four corners:** all four corners cut a little.
* **Corner brackets:** a quiet fill, a faint edge and bright accent brackets at the corners.
* **Soft corners:** rounded.
* **Sleek, lit edges (the default):** rounded corners (about a fifth of the short side, 6 to 12 dp), one fine edge that is lit along the top and fades darker toward the bottom, a body that is a little lighter at the top and darker at the bottom, and a soft shadow under it: a quiet 3D look. The shadow is a strip of 1.5 dp inside the panel, so nothing is cut off at its edge. It is drawn the same way on every card, tile, row and button, and it is the last in the cycle, so a choice stored by an earlier version keeps its number. A new install starts with it; a shape you chose yourself stays.
* **Plain rectangles:** sharp, as before.

It applies to the MENU tiles and box, the settings rows and headers, the cards of the dashboard and of the video (statistics, radar, charts,
checklist, compass, horizon, value cards), the banners and the warning bar. **Warnings keep a solid fill**: with brackets selected they are
cut at two corners instead, because brackets would leave them nearly empty. The stick boxes stay plain rectangles (they are measuring
displays), and so do the switches and the big text pages. The corner geometry is plain Java with tests; the style is read each time a view
draws, so a change shows at once.

## Colour theme and night mode

*Settings > Display* has a row of six squares: five preset accent colours (sky blue, the original; green; amber; violet; coral) and a sixth square, **+**, that opens a colour picker with hue, saturation and brightness. The accent colour is the colour of titles, tile captions, switches, selected rows and the edge of the cards. The choice is kept and is part of the settings backup, and the screen is built again with it (as for a new language). Data colours (the lines of the charts, the manoeuvre colours of the replay and the 3D view) keep their own colours so they can still be told apart. With the sunlight theme on, a chosen accent is shown as a darker tone of the same hue.

A second row of six squares sets the **background color of boxes, buttons and tiles** (slate, the original; charcoal; navy; forest; plum; and a picker for any dark colour, up to a third of full brightness so the white text stays readable). The cards, tiles, rows, the MENU and the panels all follow it, each keeping its own transparency and its own lighter or darker tone. The sunlight theme and the night mode have their own tables and ignore it.

**Night mode (dim red)** turns every colour of the panels, the menu and the cards into a dim red of the same lightness, so the screen does not spoil the eyes' adaptation to the dark. The video is turned into a dim red picture as well (a colour matrix on the video layer, which costs no extra copy; it does not apply to the SurfaceView of the video latency lab). Warnings are told apart by brightness, as there is only one colour: good is dim, warning is stronger and bad is the brightest. The night mode and the sunlight theme exclude each other: turning one on turns the other off. A few drawn parts (such as the sky of the horizon) may keep a colour; tell me where in the issue tracker.

## Chinese

Some radios, the AX12 among them, ship without a Chinese system font, and every Chinese text would show as empty boxes. The app therefore
carries **Noto Sans SC** (SIL OFL), cut down to the 733 characters its Chinese texts use plus the usual punctuation (two weights, 207 KB
each), and uses it for all text when the language is Chinese. Chinese can now be chosen on every radio, in *Settings > Language* (it comes
after German). Numbers stay in Teko. A test checks that every character of the Chinese texts is in the font, so a text added later cannot
silently show as a box. When you add a Chinese text, run `python3 tools/make_fonts.py` (it needs `pip install fonttools brotli`) and the
font files are rebuilt with every character of the Chinese texts; then run the tests.
