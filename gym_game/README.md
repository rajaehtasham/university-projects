# Iron Titan Gym Simulator (Java)

An interactive 2D open-floor Gym Simulator & Brawler built in pure **Java SE (Swing + Java2D + Java Sound API)** with zero external dependencies.

## Features
- **Use Every Gym Equipment & Perform Every Exercise** across 5 gym zones:
  - **Free Weights Zone**: Bench Press (Flat, Incline, Close-Grip), Power Squat Rack (Back Squat, Front Squat, Overhead Press), Deadlift Platform (Conventional Deadlift, RDL, Barbell Row), Dumbbell Rack (Bicep Curls, Hammer Curls, Lateral Raises, Arnold Press).
  - **Cable & Machine Zone**: Lat Pulldown Station (Wide Lat Pulldown, Seated Row), Leg Press Machine (45° Leg Press, Calf Raises), Cable Crossover Tower (Cable Flyes, Tricep Pushdowns, Face Pulls, Cable Crunches), Pull-Up & Dip Tower (Pull-Ups, Chin-Ups, Weighted Dips, Hanging Leg Raises).
  - **Cardio & Endurance Zone**: Pro Treadmill (Steady Run, HIIT Sprints), Spin Cycle Bike (Endurance Cycling, Hill Climb), Rowing Ergometer (2000m Row, Power Sprint Strokes).
  - **Boxing & Combat Zone**: Heavy Punching Bags (Boxing Combos, Power Hooks, Muay Thai Kicks) + Sparring Ring.
  - **Recovery & Locker Lounge**: Protein Shake Bar (Whey Shake, Pre-Workout Boost, Recovery Meal) & Physique Mirror/Locker (Full Stats Breakdown, Outfit Color Picker, Save/Load).
- **Dynamic Character Growth**: Training any of the 8 muscle/skill groups (`CHEST`, `BACK`, `ARMS`, `SHOULDERS`, `LEGS`, `CORE`, `CARDIO`, `COMBAT`) visibly widens your character's shoulders/arms and directly increases punch damage, kick damage, movement speed, defense, energy regeneration, and max HP.
- **Autonomous AI Gym Members**: 9 named NPCs (`Big Marcus`, `Chad`, `Elena`, `Coach Kai`, `Mia`, `Rex`, `Tiny Tim`, `Viktor`, and `Bouncer Tank`) roam the gym, occupy and animate on equipment, chat, give tips, yield machines, accept fair spars, or retaliate if attacked.
- **Dual Camera Perspectives (FPP & TPP)**: Press **`V`** anytime to switch seamlessly between **First-Person Perspective (FPP)** (3D raycasted gym floor, projected 3D machines/members, and first-person animated fists, dumbbells, heavy bags, and overhead barbell bench presses) and **Third-Person Perspective (TPP)**.
- **Rotating Gym Quests & Pro Shop Gear**: Live HUD quest tracker rewarding bonus Cash, XP, and Respect, plus permanent gear upgrades at the Shake Bar & Pro Shop (**Heavy Wrist Wraps**, **Pro Boxing Gloves**, and **Champion Lifting Belt**).
- **Rich Animations & Bench Press Aggression**: Effort grunts and metallic iron plate clangs on heavy lifts, aggression strain aura, chalk bursts, camera micro-shake, combat slash arcs, shockwaves, dash trails, and flex emotes (`B`).
- **Real-Time Combat System**: Light punch combos, heavy kicks with knockback, directional blocking, special slam attack (Pump Meter), hit sparks, screen shake, and Bouncer intervention if you pick unprovoked fights.

## Project Structure (OOP Architecture)
- `src/com/irontitan/Main.java` — Application entry point
- `src/com/irontitan/model/` — `MuscleGroup`, `Exercise`, `CharacterStats`, `QuestManager`, `AttackEffect`, `FloatingText`, `Particle`, `GameSaveManager`
- `src/com/irontitan/equipment/` — `Interactable`, `EquipmentZone`, `GymEquipment` (abstract) and 14 concrete stations
- `src/com/irontitan/entities/` — `Combatant`, `GymCharacter` (abstract), `Player`, `GymMember`, `NpcPersonality`
- `src/com/irontitan/world/` — `GymWorld` (map zones, collision, AI spawning, combat hit resolution)
- `src/com/irontitan/audio/` — `SoundFX` (procedural Java Sound synthesizer for punches, bench press grunts, plate clangs, dashes, and level-ups)
- `src/com/irontitan/ui/` — `GamePanel`, `FirstPersonRenderer`, `GameHUD`, `WorkoutMiniGame`, `ModalMenu`, `GymGameFrame`

## Controls
| Action | Key / Mouse |
| --- | --- |
| Toggle FPP / TPP Camera | `V` |
| Move Character (Strafe in FPP) | `W A S D` or `Arrow Keys` |
| Turn Camera in FPP | `Mouse Move` or `Left / Right Arrows` |
| Dash / Dodge Step (Free-Roam) | `Space` |
| Flex / Taunt Pose | `B` |
| Use Equipment / Station | `E` |
| Perform Rep (Workout Mini-Game) | `Space` or `Left Click` |
| Switch Exercise on Machine | `1` – `4` |
| Talk / Spot / Challenge Member | `T` |
| Quick Spar Challenge | `F` |
| Light Punch Combo | `J` or `Left Click` |
| Heavy Kick / Strike | `K` or `Right Click` |
| Block / Guard | `L` or `Shift` |
| Special Titan Slam (50% Pump) | `U` |
| Mute / Unmute Sound | `M` |
| Player Guide / Controls | `H` |

## Compile & Run
```powershell
mkdir out -Force
Get-ChildItem -Recurse -Filter *.java src | ForEach-Object { '"' + $_.FullName.Replace('\', '/') + '"' } | Set-Content -Encoding ASCII sources.txt
javac -d out '@sources.txt'
Remove-Item sources.txt
java -cp out com.irontitan.Main
```
Or simply double-click `build_and_run.bat` on Windows.
