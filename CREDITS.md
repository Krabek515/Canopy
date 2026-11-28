# Сторонние материалы

Своего кода здесь уже есть. Свои рисунки — плоские 16×16 в `assets/canopy/textures`: мачете, зубило, таро, горький лист, колючий куст, дыхательный побег, фляга, мясо, шкура, нить, самородок, отвары, дневник, респиратор, плетёнка, шкура-одежда, настил, холст груза, ил, жила, шёлковый узел, волокно и срез бамбука. Иконка яда `assets/canopy/textures/mob_effect/venom.png` — плоский зелёный квадрат. Обезьяна — свои коробки и `assets/canopy/textures/entity/monkey.png`.

Колья в яме — блок `minecraft:pointed_dripstone`, его видно только после провала. Треск ветки над грузом — звук `WOOD_BREAK`, шорох ткани — `WOOL_BREAK`. Высокое дерево и рощи ставят блоки `minecraft:jungle_log`, `minecraft:jungle_leaves`, `minecraft:vine` и иногда `minecraft:cocoa`. Чужая стоянка ставит `minecraft:campfire` погасшим и `minecraft:bamboo_fence`. Шорох записи — звук `BOOK_PAGE_TURN`. Надетая одежда и респиратор используют свои слои `assets/canopy/textures/models/armor/fiber_layer_*.png`, `hide_layer_*.png`, `respirator_layer_1.png` (те же файлы продублированы в `assets/minecraft/` для пути ванильного рендерера). Тяжёлый вдох — звук `PLAYER_BREATH`. Слои леса тоже только событиями: попугай, шаг по лиане, лягушка, капель сталактита, пещерный гул, шаг по траве перед прыжком кошки. Файлы ванили не копировались. Своих записей живого звука в репозитории нет — все звериные голоса синтезированы математически. Интерфейсные звуки (страница, ткань, вдох) — события ванили, файлы не копируются.

Ягуар, агути, змея, обезьяна, капибара, тапир, кайман, горилла и тукан — свои geo-модели и анимации на GeckoLib 4 (MPL-2.0, geckolib) со своими текстурами `assets/canopy/geo`, `assets/canopy/animations` и `assets/canopy/textures/entity`. Звуки зверей — `assets/canopy/sounds/*.ogg`. Голоса ягуара, обезьяны и тукана — реальные записи животных со свободными лицензиями, сегментированы и обработаны ffmpeg:
- ягуар — «Jaguar saw» by About Zoos, CC BY 4.0 (wikimedia.org/wiki/File:Jaguar_saw.flac)
- обезьяна — «Mantled Howler Monkey», запись British Library в Коста-Рике, CC BY 4.0 (wikimedia.org/wiki/File:Mantled_Howler_Monkey_(Alouatta_palliata)_(W_ALOUATTA_PALLIATA_R1_C2).ogg) и «BioAcoustica 2- howler cuevas short» by Alex Munro, CC BY 3.0
- тукан — «Toco Toucan call (Ramphastos toco)», CC BY (wikimedia.org/wiki/File:Toco_Toucan_call_(Ramphastos_toco).ogg)
- кайман — «Alligator hiss», public domain (wikimedia.org/wiki/File:Alligatorhiss.ogg)
- агути — «Screaming guinea pig», CC0 (wikimedia.org/wiki/File:Screaming-guinea-pig.ogg)
Капибара, горилла и тапир озвучены производными тех же разрешённых записей с питч- и тембр-обработкой: капибара — замедленный крик морской свинки CC0 (одно семейство Caviidae, зоологически близкий голос), горилла — низкочастотная обработка рева ревуна CC BY (крупные приматы), тапир — свистовая обработка крика тукана CC BY. Змея — процедурный синтез генератором `tools/sound/Synth.java`: шипение — широкополосный шум, синтез здесь близок к оригиналу по самой природе звука.

Каучуковый нарост, глиняная печь, настил на сваях, полотно гамака, осколок кости, костяное мачете, листовая чаша сока, миска похлёбки и иконки HUD — свои плоские рисунки из `tools/art`. Гамак по механике наследует ванильную кровать (`BedBlock`), но рисует своё полотно `client/HammockRenderer`.

Когда появится звук, текстура или фрагмент с чужой свободной лицензией, сюда добавляется строка: что это, автор, ссылка, лицензия. Без такой строки файл в репозиторий не кладём.

Minecraft и Forge — отдельные произведения. Их файлы мы не копируем в этот репозиторий. Forge используется как зависимость, его лицензия LGPL на наш код не распространяется.
