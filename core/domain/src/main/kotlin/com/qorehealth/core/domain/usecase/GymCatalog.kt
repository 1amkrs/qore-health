package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.EquipmentType
import com.qorehealth.core.domain.model.ExerciseDef
import com.qorehealth.core.domain.model.MuscleGroup
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.RoutineExerciseTarget

/**
 * Curated offline exercise library and starter routines.
 * Reference templates only: no session history, volume, or PR data is ever seeded.
 */
object GymCatalog {

    val starterExercises: List<ExerciseDef> = listOf(
        // Chest
        ExerciseDef("ex-bench-barbell", "Barbell Bench Press", MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS), EquipmentType.BARBELL, "Plant feet, retract shoulders, lower to mid-chest, drive up smoothly."),
        ExerciseDef("ex-bench-dumbbell", "Dumbbell Bench Press", MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS), EquipmentType.DUMBBELL, "Control the descent to a deep stretch and press evenly overhead."),
        ExerciseDef("ex-incline-db", "Incline Dumbbell Press", MuscleGroup.CHEST, listOf(MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS), EquipmentType.DUMBBELL, "Set bench to 30 degrees and press slightly inward at the top."),
        ExerciseDef("ex-incline-bb", "Incline Barbell Press", MuscleGroup.CHEST, listOf(MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS), EquipmentType.BARBELL, "Lower cleanly to upper chest while keeping elbows tucked ~45 degrees."),
        ExerciseDef("ex-cable-fly", "Cable Chest Fly", MuscleGroup.CHEST, emptyList(), EquipmentType.CABLE, "Keep a soft bend in elbows and squeeze palms together across your chest."),
        ExerciseDef("ex-pushup", "Push-up", MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS, MuscleGroup.CORE), EquipmentType.BODYWEIGHT, "Maintain a rigid plank line from head to heels throughout each rep."),
        ExerciseDef("ex-chest-dip", "Chest Dip", MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS), EquipmentType.BODYWEIGHT, "Lean torso forward slightly and stop before shoulder strain."),

        // Back
        ExerciseDef("ex-pullup", "Pull-up", MuscleGroup.BACK, listOf(MuscleGroup.BICEPS), EquipmentType.BODYWEIGHT, "Lead with your chest toward the bar and control the full hang."),
        ExerciseDef("ex-lat-pulldown", "Lat Pulldown", MuscleGroup.BACK, listOf(MuscleGroup.BICEPS), EquipmentType.CABLE, "Pull elbows straight down toward your ribs without swinging back."),
        ExerciseDef("ex-barbell-row", "Barbell Bent-Over Row", MuscleGroup.BACK, listOf(MuscleGroup.BICEPS, MuscleGroup.CORE), EquipmentType.BARBELL, "Hinge solidly at the hips and pull the bar into your lower ribs."),
        ExerciseDef("ex-db-row", "Single-Arm Dumbbell Row", MuscleGroup.BACK, listOf(MuscleGroup.BICEPS), EquipmentType.DUMBBELL, "Pull elbow toward your hip and pause briefly at full contraction."),
        ExerciseDef("ex-seated-cable-row", "Seated Cable Row", MuscleGroup.BACK, listOf(MuscleGroup.BICEPS), EquipmentType.CABLE, "Keep torso tall, squeeze shoulder blades together, avoid leaning back."),
        ExerciseDef("ex-face-pull", "Face Pull", MuscleGroup.BACK, listOf(MuscleGroup.SHOULDERS), EquipmentType.CABLE, "Pull rope toward forehead with thumbs pointing behind you."),
        ExerciseDef("ex-deadlift", "Conventional Deadlift", MuscleGroup.BACK, listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES), EquipmentType.BARBELL, "Brace core hard, keep bar close to shins, push the floor away."),

        // Shoulders
        ExerciseDef("ex-ohp-barbell", "Overhead Barbell Press", MuscleGroup.SHOULDERS, listOf(MuscleGroup.TRICEPS, MuscleGroup.CORE), EquipmentType.BARBELL, "Squeeze glutes and brace ribs while pressing straight overhead."),
        ExerciseDef("ex-ohp-db", "Seated Dumbbell Press", MuscleGroup.SHOULDERS, listOf(MuscleGroup.TRICEPS), EquipmentType.DUMBBELL, "Lower dumbbells to ear level and press up without clanking."),
        ExerciseDef("ex-lateral-raise", "Dumbbell Lateral Raise", MuscleGroup.SHOULDERS, emptyList(), EquipmentType.DUMBBELL, "Raise arms softly bent to shoulder height with controlled lowering."),
        ExerciseDef("ex-cable-lateral", "Cable Lateral Raise", MuscleGroup.SHOULDERS, emptyList(), EquipmentType.CABLE, "Keep constant tension from hip height up to shoulder level."),
        ExerciseDef("ex-rear-delt-fly", "Rear Delt Fly", MuscleGroup.SHOULDERS, listOf(MuscleGroup.BACK), EquipmentType.DUMBBELL, "Hinge forward and sweep arms wide to squeeze the upper back."),

        // Biceps
        ExerciseDef("ex-bb-curl", "Barbell Curl", MuscleGroup.BICEPS, listOf(MuscleGroup.FOREARMS), EquipmentType.BARBELL, "Keep elbows pinned near your sides and resist swaying your torso."),
        ExerciseDef("ex-db-curl", "Alternating Dumbbell Curl", MuscleGroup.BICEPS, listOf(MuscleGroup.FOREARMS), EquipmentType.DUMBBELL, "Supinate smoothly on the way up and lower all the way down."),
        ExerciseDef("ex-hammer-curl", "Hammer Curl", MuscleGroup.BICEPS, listOf(MuscleGroup.FOREARMS), EquipmentType.DUMBBELL, "Keep neutral palms facing inward for balanced arm development."),
        ExerciseDef("ex-cable-curl", "Cable Curl", MuscleGroup.BICEPS, emptyList(), EquipmentType.CABLE, "Constant cable tension throughout the full curl arc."),

        // Triceps
        ExerciseDef("ex-tricep-pushdown", "Cable Rope Pushdown", MuscleGroup.TRICEPS, emptyList(), EquipmentType.CABLE, "Lock elbows in place and spread the rope gently at lockout."),
        ExerciseDef("ex-overhead-tri", "Overhead Dumbbell Extension", MuscleGroup.TRICEPS, emptyList(), EquipmentType.DUMBBELL, "Keep upper arms vertical and get a smooth stretch behind the head."),
        ExerciseDef("ex-skull-crusher", "EZ-Bar Skull Crusher", MuscleGroup.TRICEPS, emptyList(), EquipmentType.BARBELL, "Lower slowly toward forehead or crown while keeping elbows stable."),
        ExerciseDef("ex-close-grip-bench", "Close-Grip Bench Press", MuscleGroup.TRICEPS, listOf(MuscleGroup.CHEST), EquipmentType.BARBELL, "Use shoulder-width grip and tuck elbows closer to your torso."),

        // Forearms
        ExerciseDef("ex-wrist-curl", "Dumbbell Wrist Curl", MuscleGroup.FOREARMS, emptyList(), EquipmentType.DUMBBELL, "Rest forearms flat on bench and curl smoothly through full range."),
        ExerciseDef("ex-farmers-carry", "Farmer's Carry", MuscleGroup.FOREARMS, listOf(MuscleGroup.CORE, MuscleGroup.SHOULDERS), EquipmentType.DUMBBELL, "Tall posture, shoulders packed down, walk steadily with heavy grips."),

        // Core
        ExerciseDef("ex-plank", "Plank Hold", MuscleGroup.CORE, emptyList(), EquipmentType.BODYWEIGHT, "Tuck pelvis slightly, squeeze glutes, breathe calmly through nose."),
        ExerciseDef("ex-hanging-knee", "Hanging Knee Raise", MuscleGroup.CORE, listOf(MuscleGroup.FOREARMS), EquipmentType.BODYWEIGHT, "Curl pelvis upward slowly instead of swinging legs with momentum."),
        ExerciseDef("ex-cable-crunch", "Cable Crunch", MuscleGroup.CORE, emptyList(), EquipmentType.CABLE, "Round upper spine down toward hips using abs rather than arms."),
        ExerciseDef("ex-dead-bug", "Dead Bug", MuscleGroup.CORE, emptyList(), EquipmentType.BODYWEIGHT, "Press lower back gently into the floor as opposite limbs extend."),
        ExerciseDef("ex-russian-twist", "Russian Twist", MuscleGroup.CORE, emptyList(), EquipmentType.BODYWEIGHT, "Rotate through the ribcage under steady control."),

        // Quads
        ExerciseDef("ex-back-squat", "Barbell Back Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES, MuscleGroup.CORE), EquipmentType.BARBELL, "Brace before descending, track knees over toes, drive up evenly."),
        ExerciseDef("ex-goblet-squat", "Goblet Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES, MuscleGroup.CORE), EquipmentType.DUMBBELL, "Keep chest proud and elbows inside knees at the bottom."),
        ExerciseDef("ex-leg-press", "Leg Press", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES), EquipmentType.MACHINE, "Lower smoothly without lifting hips off the pad."),
        ExerciseDef("ex-leg-ext", "Leg Extension", MuscleGroup.QUADS, emptyList(), EquipmentType.MACHINE, "Pause briefly at the top and lower with controlled tension."),
        ExerciseDef("ex-bulgarian-split", "Bulgarian Split Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS), EquipmentType.DUMBBELL, "Control the knee smoothly downward and push hard through front heel."),
        ExerciseDef("ex-walking-lunge", "Walking Lunge", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES), EquipmentType.DUMBBELL, "Take crisp, stable strides keeping torso upright."),
        ExerciseDef("fdb-bodyweight-squat", "Bodyweight Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS), EquipmentType.BODYWEIGHT, "Stand with feet shoulder width apart, sit back cleanly, keep chest proud and knees tracking out."),
        ExerciseDef("fdb-bodyweight-walking-lunge", "Bodyweight Walking Lunge", MuscleGroup.QUADS, listOf(MuscleGroup.CALVES, MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS), EquipmentType.BODYWEIGHT, "Step forward with upright posture, lower rear knee gently, drive up through lead heel."),

        // Hamstrings
        ExerciseDef("ex-rdl", "Romanian Deadlift", MuscleGroup.HAMSTRINGS, listOf(MuscleGroup.GLUTES, MuscleGroup.BACK), EquipmentType.BARBELL, "Push hips straight back while sliding bar smoothly down thighs."),
        ExerciseDef("ex-db-rdl", "Dumbbell RDL", MuscleGroup.HAMSTRINGS, listOf(MuscleGroup.GLUTES), EquipmentType.DUMBBELL, "Soft knee bend, stop as soon as hips finish moving backward."),
        ExerciseDef("ex-leg-curl", "Seated Leg Curl", MuscleGroup.HAMSTRINGS, emptyList(), EquipmentType.MACHINE, "Pull heels cleanly all the way under and pause briefly."),
        ExerciseDef("ex-glute-ham", "Nordic Curl (Assisted)", MuscleGroup.HAMSTRINGS, emptyList(), EquipmentType.BODYWEIGHT, "Lower slowly using eccentric hamstring control."),

        // Glutes
        ExerciseDef("ex-hip-thrust", "Barbell Hip Thrust", MuscleGroup.GLUTES, listOf(MuscleGroup.HAMSTRINGS), EquipmentType.BARBELL, "Drive hips up to full lockout, chin tucked, squeeze glutes at top."),
        ExerciseDef("ex-glute-bridge", "Dumbbell Glute Bridge", MuscleGroup.GLUTES, listOf(MuscleGroup.HAMSTRINGS), EquipmentType.DUMBBELL, "Avoid arching lower back; stop at a clean shoulder-to-knee line."),
        ExerciseDef("ex-kb-swing", "Kettlebell Swing", MuscleGroup.GLUTES, listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.CORE), EquipmentType.KETTLEBELL, "Snap hips powerfully forward; arms only guide the bell."),

        // Calves
        ExerciseDef("ex-standing-calf", "Standing Calf Raise", MuscleGroup.CALVES, emptyList(), EquipmentType.MACHINE, "Pause at the bottom stretch and squeeze cleanly onto balls of feet."),
        ExerciseDef("ex-seated-calf", "Seated Calf Raise", MuscleGroup.CALVES, emptyList(), EquipmentType.MACHINE, "Full ankle range of motion with slow eccentric control.")
    )

    val starterRoutines: List<RoutineDef> = listOf(
        RoutineDef(
            id = "routine-push",
            name = "Push",
            folder = "PPL",
            isStarter = true,
            exercises = listOf(
                RoutineExerciseTarget("ex-bench-barbell", targetSets = 3, targetReps = 8, restSeconds = 120),
                RoutineExerciseTarget("ex-incline-db", targetSets = 3, targetReps = 10, restSeconds = 90),
                RoutineExerciseTarget("ex-ohp-db", targetSets = 3, targetReps = 10, restSeconds = 90),
                RoutineExerciseTarget("ex-lateral-raise", targetSets = 3, targetReps = 12, restSeconds = 60),
                RoutineExerciseTarget("ex-tricep-pushdown", targetSets = 3, targetReps = 12, restSeconds = 60)
            )
        ),
        RoutineDef(
            id = "routine-pull",
            name = "Pull",
            folder = "PPL",
            isStarter = true,
            exercises = listOf(
                RoutineExerciseTarget("ex-lat-pulldown", targetSets = 3, targetReps = 10, restSeconds = 90),
                RoutineExerciseTarget("ex-barbell-row", targetSets = 3, targetReps = 8, restSeconds = 120),
                RoutineExerciseTarget("ex-seated-cable-row", targetSets = 3, targetReps = 12, restSeconds = 90),
                RoutineExerciseTarget("ex-face-pull", targetSets = 3, targetReps = 15, restSeconds = 60),
                RoutineExerciseTarget("ex-db-curl", targetSets = 3, targetReps = 12, restSeconds = 60)
            )
        ),
        RoutineDef(
            id = "routine-legs",
            name = "Legs",
            folder = "PPL",
            isStarter = true,
            exercises = listOf(
                RoutineExerciseTarget("ex-back-squat", targetSets = 3, targetReps = 8, restSeconds = 120),
                RoutineExerciseTarget("ex-rdl", targetSets = 3, targetReps = 10, restSeconds = 120),
                RoutineExerciseTarget("ex-leg-press", targetSets = 3, targetReps = 12, restSeconds = 90),
                RoutineExerciseTarget("ex-leg-curl", targetSets = 3, targetReps = 12, restSeconds = 60),
                RoutineExerciseTarget("ex-standing-calf", targetSets = 4, targetReps = 15, restSeconds = 60)
            )
        ),
        RoutineDef(
            id = "routine-full-body",
            name = "Full Body",
            folder = "Essentials",
            isStarter = true,
            exercises = listOf(
                RoutineExerciseTarget("ex-goblet-squat", targetSets = 3, targetReps = 10, restSeconds = 90),
                RoutineExerciseTarget("ex-bench-dumbbell", targetSets = 3, targetReps = 10, restSeconds = 90),
                RoutineExerciseTarget("ex-db-row", targetSets = 3, targetReps = 10, restSeconds = 90),
                RoutineExerciseTarget("ex-ohp-db", targetSets = 3, targetReps = 10, restSeconds = 90),
                RoutineExerciseTarget("ex-plank", targetSets = 3, targetReps = 1, restSeconds = 60)
            )
        )
    )
}
