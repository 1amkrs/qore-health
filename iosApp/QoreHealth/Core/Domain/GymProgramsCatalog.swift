import Foundation

enum GymProgramsCatalog {
    static let starterExercises: [ExerciseDef] = [
        ExerciseDef(id: "ex-bench-barbell", name: "Barbell Bench Press", primaryMuscle: .chest, secondaryMuscles: [.triceps, .shoulders], equipment: .barbell, cue: "Plant feet, retract shoulders, lower to mid-chest, drive up smoothly."),
        ExerciseDef(id: "ex-bench-dumbbell", name: "Dumbbell Bench Press", primaryMuscle: .chest, secondaryMuscles: [.triceps, .shoulders], equipment: .dumbbell, cue: "Control the descent to a deep stretch and press evenly overhead."),
        ExerciseDef(id: "ex-incline-db", name: "Incline Dumbbell Press", primaryMuscle: .chest, secondaryMuscles: [.shoulders, .triceps], equipment: .dumbbell, cue: "Set bench to 30 degrees and press slightly inward at the top."),
        ExerciseDef(id: "ex-incline-bb", name: "Incline Barbell Press", primaryMuscle: .chest, secondaryMuscles: [.shoulders, .triceps], equipment: .barbell, cue: "Lower cleanly to upper chest while keeping elbows tucked ~45 degrees."),
        ExerciseDef(id: "ex-cable-fly", name: "Cable Chest Fly", primaryMuscle: .chest, equipment: .cable, cue: "Keep a soft bend in elbows and squeeze palms together across your chest."),
        ExerciseDef(id: "ex-pushup", name: "Push-up", primaryMuscle: .chest, secondaryMuscles: [.triceps, .core], equipment: .bodyweight, cue: "Maintain a rigid plank line from head to heels throughout each rep."),
        ExerciseDef(id: "ex-chest-dip", name: "Chest Dip", primaryMuscle: .chest, secondaryMuscles: [.triceps, .shoulders], equipment: .bodyweight, cue: "Lean torso forward slightly and stop before shoulder strain."),
        ExerciseDef(id: "ex-pullup", name: "Pull-up", primaryMuscle: .back, secondaryMuscles: [.biceps], equipment: .bodyweight, cue: "Lead with your chest toward the bar and control the full hang."),
        ExerciseDef(id: "ex-lat-pulldown", name: "Lat Pulldown", primaryMuscle: .back, secondaryMuscles: [.biceps], equipment: .cable, cue: "Pull elbows straight down toward your ribs without swinging back."),
        ExerciseDef(id: "ex-barbell-row", name: "Barbell Bent-Over Row", primaryMuscle: .back, secondaryMuscles: [.biceps, .core], equipment: .barbell, cue: "Hinge solidly at the hips and pull the bar into your lower ribs."),
        ExerciseDef(id: "ex-db-row", name: "Single-Arm Dumbbell Row", primaryMuscle: .back, secondaryMuscles: [.biceps], equipment: .dumbbell, cue: "Pull elbow toward your hip and pause briefly at full contraction."),
        ExerciseDef(id: "ex-seated-cable-row", name: "Seated Cable Row", primaryMuscle: .back, secondaryMuscles: [.biceps], equipment: .cable, cue: "Keep torso tall, squeeze shoulder blades together, avoid leaning back."),
        ExerciseDef(id: "ex-face-pull", name: "Face Pull", primaryMuscle: .back, secondaryMuscles: [.shoulders], equipment: .cable, cue: "Pull rope toward forehead with thumbs pointing behind you."),
        ExerciseDef(id: "ex-deadlift", name: "Conventional Deadlift", primaryMuscle: .back, secondaryMuscles: [.hamstrings, .glutes], equipment: .barbell, cue: "Brace core hard, keep bar close to shins, push the floor away."),
        ExerciseDef(id: "ex-ohp-barbell", name: "Overhead Barbell Press", primaryMuscle: .shoulders, secondaryMuscles: [.triceps, .core], equipment: .barbell, cue: "Squeeze glutes and brace ribs while pressing straight overhead."),
        ExerciseDef(id: "ex-ohp-db", name: "Seated Dumbbell Press", primaryMuscle: .shoulders, secondaryMuscles: [.triceps], equipment: .dumbbell, cue: "Lower dumbbells to ear level and press up without clanking."),
        ExerciseDef(id: "ex-lateral-raise", name: "Dumbbell Lateral Raise", primaryMuscle: .shoulders, equipment: .dumbbell, cue: "Raise arms softly bent to shoulder height with controlled lowering."),
        ExerciseDef(id: "ex-cable-lateral", name: "Cable Lateral Raise", primaryMuscle: .shoulders, equipment: .cable, cue: "Keep constant tension from hip height up to shoulder level."),
        ExerciseDef(id: "ex-rear-delt-fly", name: "Rear Delt Fly", primaryMuscle: .shoulders, secondaryMuscles: [.back], equipment: .dumbbell, cue: "Hinge forward and sweep arms wide to squeeze the upper back."),
        ExerciseDef(id: "ex-bb-curl", name: "Barbell Curl", primaryMuscle: .biceps, secondaryMuscles: [.forearms], equipment: .barbell, cue: "Keep elbows pinned near your sides and resist swaying your torso."),
        ExerciseDef(id: "ex-db-curl", name: "Alternating Dumbbell Curl", primaryMuscle: .biceps, secondaryMuscles: [.forearms], equipment: .dumbbell, cue: "Supinate smoothly on the way up and lower all the way down."),
        ExerciseDef(id: "ex-hammer-curl", name: "Hammer Curl", primaryMuscle: .biceps, secondaryMuscles: [.forearms], equipment: .dumbbell, cue: "Keep neutral palms facing inward for balanced arm development."),
        ExerciseDef(id: "ex-cable-curl", name: "Cable Curl", primaryMuscle: .biceps, equipment: .cable, cue: "Constant cable tension throughout the full curl arc."),
        ExerciseDef(id: "ex-tricep-pushdown", name: "Cable Rope Pushdown", primaryMuscle: .triceps, equipment: .cable, cue: "Lock elbows in place and spread the rope gently at lockout."),
        ExerciseDef(id: "ex-overhead-tri", name: "Overhead Dumbbell Extension", primaryMuscle: .triceps, equipment: .dumbbell, cue: "Keep upper arms vertical and get a smooth stretch behind the head."),
        ExerciseDef(id: "ex-skull-crusher", name: "EZ-Bar Skull Crusher", primaryMuscle: .triceps, equipment: .barbell, cue: "Lower slowly toward forehead or crown while keeping elbows stable."),
        ExerciseDef(id: "ex-close-grip-bench", name: "Close-Grip Bench Press", primaryMuscle: .triceps, secondaryMuscles: [.chest], equipment: .barbell, cue: "Use shoulder-width grip and tuck elbows closer to your torso."),
        ExerciseDef(id: "ex-wrist-curl", name: "Dumbbell Wrist Curl", primaryMuscle: .forearms, equipment: .dumbbell, cue: "Rest forearms flat on bench and curl smoothly through full range."),
        ExerciseDef(id: "ex-farmers-carry", name: "Farmer's Carry", primaryMuscle: .forearms, secondaryMuscles: [.core, .shoulders], equipment: .dumbbell, cue: "Tall posture, shoulders packed down, walk steadily with heavy grips."),
        ExerciseDef(id: "ex-plank", name: "Plank Hold", primaryMuscle: .core, equipment: .bodyweight, cue: "Tuck pelvis slightly, squeeze glutes, breathe calmly through nose."),
        ExerciseDef(id: "ex-hanging-knee", name: "Hanging Knee Raise", primaryMuscle: .core, secondaryMuscles: [.forearms], equipment: .bodyweight, cue: "Curl pelvis upward slowly instead of swinging legs with momentum."),
        ExerciseDef(id: "ex-cable-crunch", name: "Cable Crunch", primaryMuscle: .core, equipment: .cable, cue: "Round upper spine down toward hips using abs rather than arms."),
        ExerciseDef(id: "ex-dead-bug", name: "Dead Bug", primaryMuscle: .core, equipment: .bodyweight, cue: "Press lower back gently into the floor as opposite limbs extend."),
        ExerciseDef(id: "ex-russian-twist", name: "Russian Twist", primaryMuscle: .core, equipment: .bodyweight, cue: "Rotate through the ribcage under steady control."),
        ExerciseDef(id: "ex-back-squat", name: "Barbell Back Squat", primaryMuscle: .quads, secondaryMuscles: [.glutes, .core], equipment: .barbell, cue: "Brace before descending, track knees over toes, drive up evenly."),
        ExerciseDef(id: "ex-goblet-squat", name: "Goblet Squat", primaryMuscle: .quads, secondaryMuscles: [.glutes, .core], equipment: .dumbbell, cue: "Keep chest proud and elbows inside knees at the bottom."),
        ExerciseDef(id: "ex-leg-press", name: "Leg Press", primaryMuscle: .quads, secondaryMuscles: [.glutes], equipment: .machine, cue: "Lower smoothly without lifting hips off the pad."),
        ExerciseDef(id: "ex-leg-ext", name: "Leg Extension", primaryMuscle: .quads, equipment: .machine, cue: "Pause briefly at the top and lower with controlled tension."),
        ExerciseDef(id: "ex-bulgarian-split", name: "Bulgarian Split Squat", primaryMuscle: .quads, secondaryMuscles: [.glutes, .hamstrings], equipment: .dumbbell, cue: "Control the knee smoothly downward and push hard through front heel."),
        ExerciseDef(id: "ex-walking-lunge", name: "Walking Lunge", primaryMuscle: .quads, secondaryMuscles: [.glutes], equipment: .dumbbell, cue: "Take crisp, stable strides keeping torso upright."),
        ExerciseDef(id: "fdb-bodyweight-squat", name: "Bodyweight Squat", primaryMuscle: .quads, secondaryMuscles: [.glutes, .hamstrings], equipment: .bodyweight, cue: "Stand with feet shoulder width apart, sit back cleanly, keep chest proud and knees tracking out."),
        ExerciseDef(id: "fdb-bodyweight-walking-lunge", name: "Bodyweight Walking Lunge", primaryMuscle: .quads, secondaryMuscles: [.calves, .glutes, .hamstrings], equipment: .bodyweight, cue: "Step forward with upright posture, lower rear knee gently, drive up through lead heel."),
        ExerciseDef(id: "ex-rdl", name: "Romanian Deadlift", primaryMuscle: .hamstrings, secondaryMuscles: [.glutes, .back], equipment: .barbell, cue: "Push hips straight back while sliding bar smoothly down thighs."),
        ExerciseDef(id: "ex-db-rdl", name: "Dumbbell RDL", primaryMuscle: .hamstrings, secondaryMuscles: [.glutes], equipment: .dumbbell, cue: "Soft knee bend, stop as soon as hips finish moving backward."),
        ExerciseDef(id: "ex-leg-curl", name: "Seated Leg Curl", primaryMuscle: .hamstrings, equipment: .machine, cue: "Pull heels cleanly all the way under and pause briefly."),
        ExerciseDef(id: "ex-glute-ham", name: "Nordic Curl (Assisted)", primaryMuscle: .hamstrings, equipment: .bodyweight, cue: "Lower slowly using eccentric hamstring control."),
        ExerciseDef(id: "ex-hip-thrust", name: "Barbell Hip Thrust", primaryMuscle: .glutes, secondaryMuscles: [.hamstrings], equipment: .barbell, cue: "Drive hips up to full lockout, chin tucked, squeeze glutes at top."),
        ExerciseDef(id: "ex-glute-bridge", name: "Dumbbell Glute Bridge", primaryMuscle: .glutes, secondaryMuscles: [.hamstrings], equipment: .dumbbell, cue: "Avoid arching lower back; stop at a clean shoulder-to-knee line."),
        ExerciseDef(id: "ex-kb-swing", name: "Kettlebell Swing", primaryMuscle: .glutes, secondaryMuscles: [.hamstrings, .core], equipment: .kettlebell, cue: "Snap hips powerfully forward; arms only guide the bell."),
        ExerciseDef(id: "ex-standing-calf", name: "Standing Calf Raise", primaryMuscle: .calves, equipment: .machine, cue: "Pause at the bottom stretch and squeeze cleanly onto balls of feet."),
        ExerciseDef(id: "ex-seated-calf", name: "Seated Calf Raise", primaryMuscle: .calves, equipment: .machine, cue: "Full ankle range of motion with slow eccentric control.")
    ]

    static let starterRoutines: [RoutineDef] = [
        RoutineDef(
            id: "routine-push", name: "Push", folder: "Push / Pull / Legs",
            exercises: [
                RoutineExerciseTarget(exerciseId: "ex-bench-barbell", targetSets: 3, targetReps: 8, restSeconds: 120),
                RoutineExerciseTarget(exerciseId: "ex-incline-db", targetSets: 3, targetReps: 10, restSeconds: 90),
                RoutineExerciseTarget(exerciseId: "ex-ohp-db", targetSets: 3, targetReps: 10, restSeconds: 90),
                RoutineExerciseTarget(exerciseId: "ex-lateral-raise", targetSets: 3, targetReps: 12, restSeconds: 60),
                RoutineExerciseTarget(exerciseId: "ex-tricep-pushdown", targetSets: 3, targetReps: 12, restSeconds: 60)
            ],
            isStarter: true
        ),
        RoutineDef(
            id: "routine-pull", name: "Pull", folder: "Push / Pull / Legs",
            exercises: [
                RoutineExerciseTarget(exerciseId: "ex-lat-pulldown", targetSets: 3, targetReps: 10, restSeconds: 90),
                RoutineExerciseTarget(exerciseId: "ex-barbell-row", targetSets: 3, targetReps: 8, restSeconds: 120),
                RoutineExerciseTarget(exerciseId: "ex-seated-cable-row", targetSets: 3, targetReps: 12, restSeconds: 90),
                RoutineExerciseTarget(exerciseId: "ex-face-pull", targetSets: 3, targetReps: 15, restSeconds: 60),
                RoutineExerciseTarget(exerciseId: "ex-db-curl", targetSets: 3, targetReps: 12, restSeconds: 60)
            ],
            isStarter: true
        ),
        RoutineDef(
            id: "routine-legs", name: "Legs", folder: "Push / Pull / Legs",
            exercises: [
                RoutineExerciseTarget(exerciseId: "ex-back-squat", targetSets: 3, targetReps: 8, restSeconds: 150),
                RoutineExerciseTarget(exerciseId: "ex-rdl", targetSets: 3, targetReps: 10, restSeconds: 120),
                RoutineExerciseTarget(exerciseId: "ex-leg-press", targetSets: 3, targetReps: 12, restSeconds: 90),
                RoutineExerciseTarget(exerciseId: "ex-leg-curl", targetSets: 3, targetReps: 12, restSeconds: 75),
                RoutineExerciseTarget(exerciseId: "ex-standing-calf", targetSets: 4, targetReps: 15, restSeconds: 60)
            ],
            isStarter: true
        ),
        RoutineDef(
            id: "routine-full", name: "Full Body", folder: "General",
            exercises: [
                RoutineExerciseTarget(exerciseId: "ex-back-squat", targetSets: 3, targetReps: 8, restSeconds: 120),
                RoutineExerciseTarget(exerciseId: "ex-bench-barbell", targetSets: 3, targetReps: 8, restSeconds: 120),
                RoutineExerciseTarget(exerciseId: "ex-barbell-row", targetSets: 3, targetReps: 10, restSeconds: 90),
                RoutineExerciseTarget(exerciseId: "ex-ohp-db", targetSets: 2, targetReps: 12, restSeconds: 75),
                RoutineExerciseTarget(exerciseId: "ex-plank", targetSets: 3, targetReps: 45, restSeconds: 60)
            ],
            isStarter: true
        )
    ]

    private static func e(_ id: String, _ sets: Int = 3, _ reps: Int = 10, _ rest: Int = 90) -> ProgramExercisePlan {
        ProgramExercisePlan(exerciseId: id, sets: sets, reps: reps, restSeconds: rest)
    }

    static let templates: [ProgramTemplate] = [
        ProgramTemplate(id: "tpl-ppl-6", name: "Push Pull Legs (Classic)", focus: "Muscle Growth", daysPerWeek: 6, level: "Intermediate", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Push A", exercises: [e("ex-bench-barbell", 4, 6, 150), e("ex-incline-db", 3, 10, 90), e("ex-ohp-db", 3, 10, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-tricep-pushdown", 3, 12, 60)]),
            ProgramDayPlan(name: "Pull A", exercises: [e("ex-deadlift", 3, 5, 180), e("ex-lat-pulldown", 3, 10, 90), e("ex-barbell-row", 3, 8, 120), e("ex-face-pull", 3, 15, 60), e("ex-db-curl", 3, 12, 60)]),
            ProgramDayPlan(name: "Legs A", exercises: [e("ex-back-squat", 4, 6, 150), e("ex-rdl", 3, 8, 120), e("ex-leg-press", 3, 12, 90), e("ex-leg-curl", 3, 12, 75), e("ex-standing-calf", 4, 15, 60)])
        ]),
        ProgramTemplate(id: "tpl-upper-lower-4", name: "Upper / Lower Split", focus: "Strength & Size", daysPerWeek: 4, level: "Beginner", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Upper A", exercises: [e("ex-bench-barbell", 4, 8, 120), e("ex-barbell-row", 4, 8, 120), e("ex-ohp-db", 3, 10, 90), e("ex-lat-pulldown", 3, 10, 90), e("ex-db-curl", 2, 12, 60), e("ex-tricep-pushdown", 2, 12, 60)]),
            ProgramDayPlan(name: "Lower A", exercises: [e("ex-back-squat", 4, 8, 150), e("ex-rdl", 3, 10, 120), e("ex-bulgarian-split", 3, 10, 90), e("ex-leg-curl", 3, 12, 75), e("ex-standing-calf", 3, 15, 60)]),
            ProgramDayPlan(name: "Upper B", exercises: [e("ex-ohp-barbell", 4, 6, 150), e("ex-pullup", 3, 8, 120), e("ex-incline-db", 3, 10, 90), e("ex-seated-cable-row", 3, 12, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-skull-crusher", 3, 10, 75)]),
            ProgramDayPlan(name: "Lower B", exercises: [e("ex-hip-thrust", 4, 10, 120), e("ex-goblet-squat", 3, 12, 90), e("ex-leg-ext", 3, 12, 75), e("ex-db-rdl", 3, 12, 90), e("ex-seated-calf", 3, 15, 60)])
        ]),
        ProgramTemplate(id: "tpl-fullbody-3", name: "Full Body Foundations", focus: "General Strength", daysPerWeek: 3, level: "Beginner", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Full Body A", exercises: [e("ex-back-squat", 3, 8, 150), e("ex-bench-barbell", 3, 8, 120), e("ex-barbell-row", 3, 10, 90), e("ex-ohp-db", 2, 12, 75), e("ex-plank", 3, 45, 60)]),
            ProgramDayPlan(name: "Full Body B", exercises: [e("ex-deadlift", 3, 5, 180), e("ex-incline-db", 3, 10, 90), e("ex-lat-pulldown", 3, 10, 90), e("ex-walking-lunge", 3, 12, 75), e("ex-hammer-curl", 2, 12, 60)]),
            ProgramDayPlan(name: "Full Body C", exercises: [e("ex-leg-press", 3, 12, 90), e("ex-bench-dumbbell", 3, 10, 90), e("ex-seated-cable-row", 3, 12, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-hanging-knee", 3, 12, 60)])
        ]),
        ProgramTemplate(id: "tpl-strength-5x5", name: "Foundational 5×5", focus: "Max Strength", daysPerWeek: 3, level: "Beginner", equipmentLabel: "Barbell", days: [
            ProgramDayPlan(name: "5×5 Day A", exercises: [e("ex-back-squat", 5, 5, 180), e("ex-bench-barbell", 5, 5, 180), e("ex-barbell-row", 5, 5, 150)]),
            ProgramDayPlan(name: "5×5 Day B", exercises: [e("ex-back-squat", 5, 5, 180), e("ex-ohp-barbell", 5, 5, 180), e("ex-deadlift", 1, 5, 180)])
        ]),
        ProgramTemplate(id: "tpl-home-db-3", name: "Home Dumbbell Builder", focus: "Muscle Growth", daysPerWeek: 3, level: "Beginner", equipmentLabel: "Home Dumbbells", days: [
            ProgramDayPlan(name: "Home Full A", exercises: [e("ex-goblet-squat", 3, 12, 90), e("ex-bench-dumbbell", 3, 10, 90), e("ex-db-row", 3, 12, 75), e("ex-ohp-db", 3, 10, 75), e("ex-plank", 3, 45, 45)]),
            ProgramDayPlan(name: "Home Full B", exercises: [e("ex-db-rdl", 3, 12, 90), e("ex-incline-db", 3, 10, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-hammer-curl", 3, 12, 60), e("ex-overhead-tri", 3, 12, 60)]),
            ProgramDayPlan(name: "Home Full C", exercises: [e("ex-bulgarian-split", 3, 10, 90), e("ex-pushup", 3, 15, 60), e("ex-rear-delt-fly", 3, 15, 60), e("ex-walking-lunge", 3, 12, 75), e("ex-russian-twist", 3, 20, 45)])
        ]),
        ProgramTemplate(id: "tpl-bw-basics", name: "Bodyweight Essentials", focus: "Calisthenics", daysPerWeek: 3, level: "Beginner", equipmentLabel: "Bodyweight", days: [
            ProgramDayPlan(name: "Bodyweight Full", exercises: [e("ex-pushup", 4, 12, 75), e("ex-pullup", 3, 6, 120), e("fdb-bodyweight-squat", 4, 15, 75), e("ex-chest-dip", 3, 8, 90), e("ex-dead-bug", 3, 12, 45), e("ex-plank", 3, 60, 60)])
        ]),
        ProgramTemplate(id: "tpl-cali-ppl", name: "Bodyweight Split", focus: "Bodyweight", daysPerWeek: 3, level: "Intermediate", equipmentLabel: "Bodyweight", days: [
            ProgramDayPlan(name: "Push", exercises: [e("ex-chest-dip", 4, 10, 120), e("ex-pushup", 4, 15, 75), e("ex-plank", 3, 60, 60)]),
            ProgramDayPlan(name: "Pull", exercises: [e("ex-pullup", 4, 8, 120), e("ex-hanging-knee", 3, 12, 60), e("ex-dead-bug", 3, 15, 45)]),
            ProgramDayPlan(name: "Legs", exercises: [e("fdb-bodyweight-squat", 4, 15, 75), e("fdb-bodyweight-walking-lunge", 3, 14, 75), e("ex-glute-ham", 3, 6, 120)])
        ]),
        ProgramTemplate(id: "tpl-phul", name: "Strength & Size (4-Day)", focus: "Balanced", daysPerWeek: 4, level: "Intermediate", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Upper Strength", exercises: [e("ex-bench-barbell", 4, 5, 180), e("ex-barbell-row", 4, 5, 150), e("ex-ohp-barbell", 3, 6, 150), e("ex-bb-curl", 3, 8, 90), e("ex-close-grip-bench", 3, 8, 90)]),
            ProgramDayPlan(name: "Lower Strength", exercises: [e("ex-back-squat", 4, 5, 180), e("ex-deadlift", 3, 5, 180), e("ex-leg-press", 3, 10, 120), e("ex-standing-calf", 4, 10, 75)]),
            ProgramDayPlan(name: "Upper Volume", exercises: [e("ex-incline-db", 3, 12, 90), e("ex-cable-fly", 3, 15, 60), e("ex-seated-cable-row", 3, 12, 90), e("ex-lateral-raise", 4, 15, 60), e("ex-cable-curl", 3, 12, 60), e("ex-tricep-pushdown", 3, 12, 60)]),
            ProgramDayPlan(name: "Lower Volume", exercises: [e("ex-rdl", 4, 10, 120), e("ex-bulgarian-split", 3, 12, 90), e("ex-leg-ext", 3, 15, 60), e("ex-leg-curl", 3, 15, 60), e("ex-seated-calf", 4, 15, 60)])
        ]),
        ProgramTemplate(id: "tpl-bro-5", name: "Body-Part Split (5-Day)", focus: "Muscle Growth", daysPerWeek: 5, level: "Intermediate", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Chest Day", exercises: [e("ex-bench-barbell", 4, 8, 120), e("ex-incline-db", 3, 10, 90), e("ex-cable-fly", 3, 12, 60), e("ex-chest-dip", 3, 10, 90)]),
            ProgramDayPlan(name: "Back Day", exercises: [e("ex-pullup", 3, 8, 120), e("ex-barbell-row", 4, 8, 120), e("ex-lat-pulldown", 3, 10, 90), e("ex-seated-cable-row", 3, 12, 75), e("ex-face-pull", 3, 15, 60)]),
            ProgramDayPlan(name: "Shoulders Day", exercises: [e("ex-ohp-barbell", 4, 8, 120), e("ex-lateral-raise", 4, 15, 60), e("ex-cable-lateral", 3, 15, 60), e("ex-rear-delt-fly", 3, 15, 60)]),
            ProgramDayPlan(name: "Arms Day", exercises: [e("ex-bb-curl", 3, 10, 75), e("ex-skull-crusher", 3, 10, 75), e("ex-hammer-curl", 3, 12, 60), e("ex-tricep-pushdown", 3, 12, 60), e("ex-wrist-curl", 2, 15, 45)]),
            ProgramDayPlan(name: "Legs Day", exercises: [e("ex-back-squat", 4, 8, 150), e("ex-rdl", 3, 10, 120), e("ex-leg-press", 3, 12, 90), e("ex-leg-ext", 3, 15, 60), e("ex-leg-curl", 3, 15, 60), e("ex-standing-calf", 4, 15, 60)])
        ]),
        ProgramTemplate(id: "tpl-glute-lower", name: "Glute & Lower Focus", focus: "Lower Body", daysPerWeek: 3, level: "Intermediate", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Glute Thrust", exercises: [e("ex-hip-thrust", 4, 10, 120), e("ex-rdl", 3, 10, 120), e("ex-bulgarian-split", 3, 10, 90), e("ex-leg-curl", 3, 12, 75)]),
            ProgramDayPlan(name: "Squat & Hinge", exercises: [e("ex-back-squat", 4, 8, 150), e("ex-glute-bridge", 3, 12, 90), e("ex-walking-lunge", 3, 12, 75), e("ex-standing-calf", 3, 15, 60)]),
            ProgramDayPlan(name: "Posterior Mix", exercises: [e("ex-kb-swing", 4, 15, 75), e("ex-db-rdl", 3, 12, 90), e("ex-leg-press", 3, 12, 90), e("ex-plank", 3, 45, 60)])
        ]),
        ProgramTemplate(id: "tpl-minimal-2", name: "Minimalist (2d / week)", focus: "Time-Efficient", daysPerWeek: 2, level: "Beginner", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Minimal A", exercises: [e("ex-back-squat", 3, 8, 120), e("ex-bench-barbell", 3, 8, 120), e("ex-lat-pulldown", 3, 10, 90), e("ex-ohp-db", 3, 10, 75)]),
            ProgramDayPlan(name: "Minimal B", exercises: [e("ex-deadlift", 3, 5, 150), e("ex-incline-db", 3, 10, 90), e("ex-seated-cable-row", 3, 10, 90), e("ex-walking-lunge", 3, 12, 75)])
        ]),
        ProgramTemplate(id: "tpl-express-30", name: "Express 30-Minute", focus: "Conditioning", daysPerWeek: 3, level: "Beginner", equipmentLabel: "Home DB", days: [
            ProgramDayPlan(name: "Express A", exercises: [e("ex-goblet-squat", 3, 12, 60), e("ex-pushup", 3, 12, 45), e("ex-db-row", 3, 12, 60), e("ex-plank", 2, 45, 45)]),
            ProgramDayPlan(name: "Express B", exercises: [e("ex-db-rdl", 3, 12, 60), e("ex-bench-dumbbell", 3, 10, 60), e("ex-ohp-db", 3, 10, 60), e("ex-dead-bug", 2, 12, 45)])
        ]),
        ProgramTemplate(id: "tpl-powerbuild", name: "Powerbuilding 4-Day", focus: "Strength & Size", daysPerWeek: 4, level: "Expert", equipmentLabel: "Barbell", days: [
            ProgramDayPlan(name: "Squat Heavy", exercises: [e("ex-back-squat", 5, 3, 180), e("ex-leg-press", 3, 12, 120), e("ex-rdl", 3, 8, 120), e("ex-cable-crunch", 3, 15, 60)]),
            ProgramDayPlan(name: "Bench Heavy", exercises: [e("ex-bench-barbell", 5, 3, 180), e("ex-close-grip-bench", 3, 8, 120), e("ex-incline-db", 3, 10, 90), e("ex-face-pull", 4, 15, 60)]),
            ProgramDayPlan(name: "Deadlift Heavy", exercises: [e("ex-deadlift", 4, 3, 180), e("ex-barbell-row", 4, 8, 120), e("ex-pullup", 3, 8, 120), e("ex-db-curl", 3, 12, 60)]),
            ProgramDayPlan(name: "Overhead Heavy", exercises: [e("ex-ohp-barbell", 5, 3, 180), e("ex-bench-dumbbell", 3, 10, 90), e("ex-lateral-raise", 4, 15, 60), e("ex-tricep-pushdown", 3, 12, 60)])
        ]),
        ProgramTemplate(id: "tpl-athlete", name: "Athletic Conditioning", focus: "Explosive & Core", daysPerWeek: 3, level: "Intermediate", equipmentLabel: "Gym", days: [
            ProgramDayPlan(name: "Athletic Mix", exercises: [e("ex-kb-swing", 4, 15, 75), e("ex-goblet-squat", 3, 10, 90), e("ex-farmers-carry", 3, 40, 75), e("ex-pullup", 3, 8, 90), e("ex-hanging-knee", 3, 12, 60)])
        ])
    ]

    static func toRoutines(_ template: ProgramTemplate) -> [RoutineDef] {
        let stamp = DateUtils.nowEpochMs()
        return template.days.enumerated().map { idx, day in
            RoutineDef(
                id: "routine-\(template.id)-\(idx)-\(stamp)",
                name: day.name,
                folder: template.name,
                exercises: day.exercises.map {
                    RoutineExerciseTarget(exerciseId: $0.exerciseId, targetSets: $0.sets, targetReps: $0.reps, restSeconds: $0.restSeconds)
                },
                isStarter: false
            )
        }
    }

    static let starterCircuits: [CircuitDef] = [
        CircuitDef(id: "circuit-tabata", name: "Classic Tabata", rounds: 8, steps: [CircuitStep(id: "s1", label: "All-out effort", workSeconds: 20, restSeconds: 10)], isStarter: true),
        CircuitDef(id: "circuit-emom-10", name: "10-Min Intervals", rounds: 10, steps: [CircuitStep(id: "s1", label: "Round work", workSeconds: 45, restSeconds: 15)], isStarter: true),
        CircuitDef(id: "circuit-core-blast", name: "Core Circuit", rounds: 3, steps: [
            CircuitStep(id: "c1", label: "Plank Hold", workSeconds: 40, restSeconds: 15),
            CircuitStep(id: "c2", label: "Dead Bug", workSeconds: 40, restSeconds: 15),
            CircuitStep(id: "c3", label: "Russian Twist", workSeconds: 40, restSeconds: 20)
        ], isStarter: true)
    ]

    static let recoveryProtocols: [RecoveryProtocol] = [
        RecoveryProtocol(id: "rec-sauna-15", kind: .sauna, name: "Sauna 15 min", summary: "15 min heat followed by 3 min cool-down.", phases: [
            RecoveryPhase(label: "Heat", seconds: 900, isHeat: true),
            RecoveryPhase(label: "Cool Down", seconds: 180)
        ]),
        RecoveryProtocol(id: "rec-cold-3", kind: .coldPlunge, name: "Cold Plunge 3 min", summary: "Controlled 3 min immersion with steady breathing.", phases: [
            RecoveryPhase(label: "Immersion", seconds: 180, isCold: true),
            RecoveryPhase(label: "Rewarm", seconds: 60)
        ]),
        RecoveryProtocol(id: "rec-contrast-3", kind: .contrast, name: "Contrast (3 rounds)", summary: "10 min heat, 2 min cold, 2 min rest × 3.", phases: (0..<3).flatMap { (r: Int) -> [RecoveryPhase] in
            var arr: [RecoveryPhase] = [
                RecoveryPhase(label: "Heat \(r + 1)", seconds: 600, isHeat: true),
                RecoveryPhase(label: "Cold \(r + 1)", seconds: 120, isCold: true)
            ]
            if r < 2 { arr.append(RecoveryPhase(label: "Rest", seconds: 120)) }
            return arr
        }),
        RecoveryProtocol(id: "rec-breath-box", kind: .breathwork, name: "Box Breathing (4-4-4-4)", summary: "6 calming cycles to lower heart rate post-workout.", phases: (0..<6).flatMap { _ in
            [
                RecoveryPhase(label: "Inhale", seconds: 4),
                RecoveryPhase(label: "Hold", seconds: 4),
                RecoveryPhase(label: "Exhale", seconds: 4),
                RecoveryPhase(label: "Hold", seconds: 4)
            ]
        })
    ]
}
