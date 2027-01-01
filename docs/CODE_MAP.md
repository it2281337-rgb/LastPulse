# Карта кода Last Pulse 0.12

Классы перечислены относительно пакета `io.github.it2281337.lastpulse`.

| Точка входа | Ответственность |
|---|---|
| `anatomy.BodyState`, `anatomy.TissueState`, `anatomy.ZoneId` | Зоны, ткани, раны, инородные тела, повязки и шины. |
| `damage`, `mobility.LimbEffects` | Приём серверного урона и применение ограничений игрока. |
| `anatomy.OrganState`, `physiology.PatientState`, `physiology.Physiology`, `simulation.PlayerPhysiology` | Состояние мозга и пациента, расчёт витальных показателей, шаг симуляции из игрового тика. |
| `infection.Infection`, `pharmacology.Condition` | Местная и общая инфекция, загрязнение, вещества и побочные эффекты. |
| `medicine.Procedure`, `medicine.Treatment` | Расчёт результата лечения, валидация применения, ход заданий и списание ресурсов. |
| `persistence.Bodies`, `persistence.StoredBody`, `persistence.BodyCodec` | Attachment игрока, жизненный цикл, NBT и миграции. Тест совместимости находится в `BodyCodecTest`. |
| `network.BodyNetwork`, `client.BodyMirror`, `client.BodyDiagram` | Снимки, дельты и ревизии, клиентская копия и визуализация тела. |

В 0.9 распределение между зонами выполняет PlayerDamage.distribute, глубокие осложнения выбирает Injuries. Care.wear создаёт тромб, TissueState.functionality учитывает ограничение, Physiology.step связывает органные раны с показателями. Пиктограммы в client/InjuryIcon, подсказки в MedicalScreen.

В 0.10 Vitals.Rhythm и Vitals.respiration хранят ритм и дыхание. Physiology.step рассчитывает переходы, PlayerPhysiology публикует simulation/PhysiologyTransition. BodyCodec отвечает за схему 5, VitalsCodec за передачу показателей, WarningHud и MedicalScreen за предупреждения.

В 0.11 integration/LegendarySurvival изолирует конфликтующие настройки и читает вложения LSO. physiology/Survival описывает входные данные. PlayerPhysiology передаёт их в Physiology.step, MedicalScreen показывает доступные показатели.

0.12 — anatomy/Limbs для трёх сегментов и прочности, medicine/Surgery для переходов пациента и резерва, Treatment и Challenge для проверки задания. network/LimbAppearance передаёт внешний вид, client/ProstheticRenderer, client/mixin его отображают. tools/SurgicalModels.mjs и tools/blockbench содержат генератор и проекты моделей предметов.

0.13 — mobility/Collapse выбирает состояние, Downed управляет позой и перетаскиванием, Joint моделирует угловое движение. damage/PlayerDamage передаёт фактический урон падения. mixin/GroundControl ограничивает движение по земле. medicine/Treatment.assist выполняет перевязку. network/Posture передаёт два флага. client/LimpMotion и client/mixin/LimpModel меняют существующую модель. Дальность задаётся в DisplayOptions и MedicalScreen.

0.14 — client/ConsoleArt задаёт палитру, ритм и пиктограммы органов. MedicalScreen отвечает за карту, круг выбора, монитор и параметры, WarningHud за предупреждения. ChallengePanel показывает траекторию и серверную оценку, CareAnimation рисует инструмент и материал. medicine/Challenge хранит геометрию, проверяет координаты, непрерывность и замыкание. Изменения логики требуют одинакового протокола 9 с обеих сторон.

0.14.1 — client/BodyDiagram хранит контуры 16 зон и проверяет попадания. MedicalScreen управляет схемой и карточками травм. ChallengePanel переводит координаты указателя в систему задания, medicine/Challenge проверяет движение на сервере. Дополнительные типы TRANSFER и AUTO требуют протокола 10.

0.16 — medicine/CareAccess управляет согласием. network/MenuNetwork.Window хранит привязку к пациенту на сервере. medicine/Treatment проверяет конфликты и расходует инвентарь медика. client/MedicalScreen получает отдельный снимок Exam. api/LastPulseApi предоставляет теги и событие ModifyRates.

0.15.2 — BodyDiagram показывает покрытие через PlayerDamage.slot и covered. Challenge.continuousAt задаёт непрерывные участки задания. ChallengePanel показывает прибор и действия по состоянию сервера. FieldGuideScreen отвечает за семь вкладок.

0.15.1 — MedicalScreen использует единую систему координат для осмотра, лечения, карточек, монитора и настроек. SupplyRing отвечает за геометрию и выбор предметов. ConsoleArt.panel задаёт общий вид карты, хранилищ и подсказок оборудования.

0.15 — progression/FieldMedicine регистрирует оборудование, профессию, сделки и дополнительные пулы добычи. Station обрабатывает действия, Cabinet использует хранилище бочки, MedicalBag хранит содержимое в компоненте предмета. PlayerPhysiology учитывает отдых на кушетке. Клиентские классы FieldDisplay и FieldStorageScreen отвечают за справочник, подсказки и контейнеры. tools/MedicalModel.mjs — общий генератор геометрии, tools/FieldModels.mjs и tools/FieldSites.mjs создают ресурсы и шаблоны NBT.
