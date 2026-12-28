package com.qorehealth.core.domain.usecase

import com.qorehealth.core.domain.model.CircuitDef
import com.qorehealth.core.domain.model.CircuitStep
import com.qorehealth.core.domain.model.ProgramDayPlan
import com.qorehealth.core.domain.model.ProgramExercisePlan
import com.qorehealth.core.domain.model.ProgramTemplate
import com.qorehealth.core.domain.model.RecoveryKind
import com.qorehealth.core.domain.model.RecoveryPhase
import com.qorehealth.core.domain.model.RecoveryProtocol
import com.qorehealth.core.domain.model.RoutineDef
import com.qorehealth.core.domain.model.RoutineExerciseTarget

/**
 * 14 original balanced strength, hypertrophy, bodyweight, and home programs,
 * plus starter HIIT/EMOM circuits and guided recovery protocols.
 * Zero copied GPLv3 code; uses Qore's starter exercise IDs cleanly.
 */
object GymProgramsCatalog {

    private fun e(id: String, sets: Int = 3, reps: Int = 10, rest: Int = 90) =
        ProgramExercisePlan(id, sets, reps, rest)

    val templates: List<ProgramTemplate> = listOf(
        ProgramTemplate(
            id = "tpl-ppl-6",
            name = "Push Pull Legs (Classic)",
            focus = "Hypertrophy",
            daysPerWeek = 6,
            level = "Intermediate",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Push A", listOf(e("ex-bench-barbell", 4, 6, 150), e("ex-incline-db", 3, 10, 90), e("ex-ohp-db", 3, 10, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-tricep-pushdown", 3, 12, 60))),
                ProgramDayPlan("Pull A", listOf(e("ex-deadlift", 3, 5, 180), e("ex-lat-pulldown", 3, 10, 90), e("ex-barbell-row", 3, 8, 120), e("ex-face-pull", 3, 15, 60), e("ex-db-curl", 3, 12, 60))),
                ProgramDayPlan("Legs A", listOf(e("ex-back-squat", 4, 6, 150), e("ex-rdl", 3, 8, 120), e("ex-leg-press", 3, 12, 90), e("ex-leg-curl", 3, 12, 75), e("ex-standing-calf", 4, 15, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-upper-lower-4",
            name = "Upper / Lower Split",
            focus = "Strength & Size",
            daysPerWeek = 4,
            level = "Beginner",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Upper A", listOf(e("ex-bench-barbell", 4, 8, 120), e("ex-barbell-row", 4, 8, 120), e("ex-ohp-db", 3, 10, 90), e("ex-lat-pulldown", 3, 10, 90), e("ex-db-curl", 2, 12, 60), e("ex-tricep-pushdown", 2, 12, 60))),
                ProgramDayPlan("Lower A", listOf(e("ex-back-squat", 4, 8, 150), e("ex-rdl", 3, 10, 120), e("ex-bulgarian-split", 3, 10, 90), e("ex-leg-curl", 3, 12, 75), e("ex-standing-calf", 3, 15, 60))),
                ProgramDayPlan("Upper B", listOf(e("ex-ohp-barbell", 4, 6, 150), e("ex-pullup", 3, 8, 120), e("ex-incline-db", 3, 10, 90), e("ex-seated-cable-row", 3, 12, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-skull-crusher", 3, 10, 75))),
                ProgramDayPlan("Lower B", listOf(e("ex-hip-thrust", 4, 10, 120), e("ex-goblet-squat", 3, 12, 90), e("ex-leg-ext", 3, 12, 75), e("ex-db-rdl", 3, 12, 90), e("ex-seated-calf", 3, 15, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-fullbody-3",
            name = "Full Body Foundations",
            focus = "General Strength",
            daysPerWeek = 3,
            level = "Beginner",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Full Body A", listOf(e("ex-back-squat", 3, 8, 150), e("ex-bench-barbell", 3, 8, 120), e("ex-barbell-row", 3, 10, 90), e("ex-ohp-db", 2, 12, 75), e("ex-plank", 3, 45, 60))),
                ProgramDayPlan("Full Body B", listOf(e("ex-deadlift", 3, 5, 180), e("ex-incline-db", 3, 10, 90), e("ex-lat-pulldown", 3, 10, 90), e("ex-walking-lunge", 3, 12, 75), e("ex-hammer-curl", 2, 12, 60))),
                ProgramDayPlan("Full Body C", listOf(e("ex-leg-press", 3, 12, 90), e("ex-bench-dumbbell", 3, 10, 90), e("ex-seated-cable-row", 3, 12, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-hanging-knee", 3, 12, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-strength-5x5",
            name = "Foundational 5×5",
            focus = "Max Strength",
            daysPerWeek = 3,
            level = "Beginner",
            equipmentLabel = "Barbell",
            days = listOf(
                ProgramDayPlan("5×5 Day A", listOf(e("ex-back-squat", 5, 5, 180), e("ex-bench-barbell", 5, 5, 180), e("ex-barbell-row", 5, 5, 150))),
                ProgramDayPlan("5×5 Day B", listOf(e("ex-back-squat", 5, 5, 180), e("ex-ohp-barbell", 5, 5, 180), e("ex-deadlift", 1, 5, 180)))
            )
        ),
        ProgramTemplate(
            id = "tpl-home-db-3",
            name = "Home Dumbbell Builder",
            focus = "Hypertrophy",
            daysPerWeek = 3,
            level = "Beginner",
            equipmentLabel = "Home DB",
            days = listOf(
                ProgramDayPlan("Home Full A", listOf(e("ex-goblet-squat", 3, 12, 90), e("ex-bench-dumbbell", 3, 10, 90), e("ex-db-row", 3, 12, 75), e("ex-ohp-db", 3, 10, 75), e("ex-plank", 3, 45, 45))),
                ProgramDayPlan("Home Full B", listOf(e("ex-db-rdl", 3, 12, 90), e("ex-incline-db", 3, 10, 90), e("ex-lateral-raise", 3, 15, 60), e("ex-hammer-curl", 3, 12, 60), e("ex-overhead-tri", 3, 12, 60))),
                ProgramDayPlan("Home Full C", listOf(e("ex-bulgarian-split", 3, 10, 90), e("ex-pushup", 3, 15, 60), e("ex-rear-delt-fly", 3, 15, 60), e("ex-walking-lunge", 3, 12, 75), e("ex-russian-twist", 3, 20, 45)))
            )
        ),
        ProgramTemplate(
            id = "tpl-bw-basics",
            name = "Bodyweight Essentials",
            focus = "Calisthenics",
            daysPerWeek = 3,
            level = "Beginner",
            equipmentLabel = "Bodyweight",
            days = listOf(
                ProgramDayPlan("Bodyweight Full", listOf(e("ex-pushup", 4, 12, 75), e("ex-pullup", 3, 6, 120), e("fdb-bodyweight-squat", 4, 15, 75), e("ex-chest-dip", 3, 8, 90), e("ex-dead-bug", 3, 12, 45), e("ex-plank", 3, 60, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-cali-ppl",
            name = "Calisthenics PPL",
            focus = "Calisthenics",
            daysPerWeek = 3,
            level = "Intermediate",
            equipmentLabel = "Bodyweight",
            days = listOf(
                ProgramDayPlan("Cali Push", listOf(e("ex-chest-dip", 4, 10, 120), e("ex-pushup", 4, 15, 75), e("ex-plank", 3, 60, 60))),
                ProgramDayPlan("Cali Pull", listOf(e("ex-pullup", 4, 8, 120), e("ex-hanging-knee", 3, 12, 60), e("ex-dead-bug", 3, 15, 45))),
                ProgramDayPlan("Cali Legs", listOf(e("fdb-bodyweight-squat", 4, 15, 75), e("fdb-bodyweight-walking-lunge", 3, 14, 75), e("ex-glute-ham", 3, 6, 120)))
            )
        ),
        ProgramTemplate(
            id = "tpl-phul",
            name = "Power & Hypertrophy (4d)",
            focus = "Hybrid",
            daysPerWeek = 4,
            level = "Intermediate",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Upper Power", listOf(e("ex-bench-barbell", 4, 5, 180), e("ex-barbell-row", 4, 5, 150), e("ex-ohp-barbell", 3, 6, 150), e("ex-bb-curl", 3, 8, 90), e("ex-close-grip-bench", 3, 8, 90))),
                ProgramDayPlan("Lower Power", listOf(e("ex-back-squat", 4, 5, 180), e("ex-deadlift", 3, 5, 180), e("ex-leg-press", 3, 10, 120), e("ex-standing-calf", 4, 10, 75))),
                ProgramDayPlan("Upper Hyper", listOf(e("ex-incline-db", 3, 12, 90), e("ex-cable-fly", 3, 15, 60), e("ex-seated-cable-row", 3, 12, 90), e("ex-lateral-raise", 4, 15, 60), e("ex-cable-curl", 3, 12, 60), e("ex-tricep-pushdown", 3, 12, 60))),
                ProgramDayPlan("Lower Hyper", listOf(e("ex-rdl", 4, 10, 120), e("ex-bulgarian-split", 3, 12, 90), e("ex-leg-ext", 3, 15, 60), e("ex-leg-curl", 3, 15, 60), e("ex-seated-calf", 4, 15, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-bro-5",
            name = "Body-Part Split (5d)",
            focus = "Hypertrophy",
            daysPerWeek = 5,
            level = "Intermediate",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Chest Day", listOf(e("ex-bench-barbell", 4, 8, 120), e("ex-incline-db", 3, 10, 90), e("ex-cable-fly", 3, 12, 60), e("ex-chest-dip", 3, 10, 90))),
                ProgramDayPlan("Back Day", listOf(e("ex-pullup", 3, 8, 120), e("ex-barbell-row", 4, 8, 120), e("ex-lat-pulldown", 3, 10, 90), e("ex-seated-cable-row", 3, 12, 75), e("ex-face-pull", 3, 15, 60))),
                ProgramDayPlan("Shoulders Day", listOf(e("ex-ohp-barbell", 4, 8, 120), e("ex-lateral-raise", 4, 15, 60), e("ex-cable-lateral", 3, 15, 60), e("ex-rear-delt-fly", 3, 15, 60))),
                ProgramDayPlan("Arms Day", listOf(e("ex-bb-curl", 3, 10, 75), e("ex-skull-crusher", 3, 10, 75), e("ex-hammer-curl", 3, 12, 60), e("ex-tricep-pushdown", 3, 12, 60), e("ex-wrist-curl", 2, 15, 45))),
                ProgramDayPlan("Legs Day", listOf(e("ex-back-squat", 4, 8, 150), e("ex-rdl", 3, 10, 120), e("ex-leg-press", 3, 12, 90), e("ex-leg-ext", 3, 15, 60), e("ex-leg-curl", 3, 15, 60), e("ex-standing-calf", 4, 15, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-glute-lower",
            name = "Glute & Lower Focus",
            focus = "Lower Body",
            daysPerWeek = 3,
            level = "Intermediate",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Glute Thrust", listOf(e("ex-hip-thrust", 4, 10, 120), e("ex-rdl", 3, 10, 120), e("ex-bulgarian-split", 3, 10, 90), e("ex-leg-curl", 3, 12, 75))),
                ProgramDayPlan("Squat & Hinge", listOf(e("ex-back-squat", 4, 8, 150), e("ex-glute-bridge", 3, 12, 90), e("ex-walking-lunge", 3, 12, 75), e("ex-standing-calf", 3, 15, 60))),
                ProgramDayPlan("Posterior Mix", listOf(e("ex-kb-swing", 4, 15, 75), e("ex-db-rdl", 3, 12, 90), e("ex-leg-press", 3, 12, 90), e("ex-plank", 3, 45, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-minimal-2",
            name = "Minimalist (2d / week)",
            focus = "Time-Efficient",
            daysPerWeek = 2,
            level = "Beginner",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Minimal A", listOf(e("ex-back-squat", 3, 8, 120), e("ex-bench-barbell", 3, 8, 120), e("ex-lat-pulldown", 3, 10, 90), e("ex-ohp-db", 3, 10, 75))),
                ProgramDayPlan("Minimal B", listOf(e("ex-deadlift", 3, 5, 150), e("ex-incline-db", 3, 10, 90), e("ex-seated-cable-row", 3, 10, 90), e("ex-walking-lunge", 3, 12, 75)))
            )
        ),
        ProgramTemplate(
            id = "tpl-express-30",
            name = "Express 30-Minute",
            focus = "Conditioning",
            daysPerWeek = 3,
            level = "Beginner",
            equipmentLabel = "Home DB",
            days = listOf(
                ProgramDayPlan("Express A", listOf(e("ex-goblet-squat", 3, 12, 60), e("ex-pushup", 3, 12, 45), e("ex-db-row", 3, 12, 60), e("ex-plank", 2, 45, 45))),
                ProgramDayPlan("Express B", listOf(e("ex-db-rdl", 3, 12, 60), e("ex-bench-dumbbell", 3, 10, 60), e("ex-ohp-db", 3, 10, 60), e("ex-dead-bug", 2, 12, 45)))
            )
        ),
        ProgramTemplate(
            id = "tpl-powerbuild",
            name = "Powerbuilding 4-Day",
            focus = "Strength & Size",
            daysPerWeek = 4,
            level = "Expert",
            equipmentLabel = "Barbell",
            days = listOf(
                ProgramDayPlan("Squat Heavy", listOf(e("ex-back-squat", 5, 3, 180), e("ex-leg-press", 3, 12, 120), e("ex-rdl", 3, 8, 120), e("ex-cable-crunch", 3, 15, 60))),
                ProgramDayPlan("Bench Heavy", listOf(e("ex-bench-barbell", 5, 3, 180), e("ex-close-grip-bench", 3, 8, 120), e("ex-incline-db", 3, 10, 90), e("ex-face-pull", 4, 15, 60))),
                ProgramDayPlan("Deadlift Heavy", listOf(e("ex-deadlift", 4, 3, 180), e("ex-barbell-row", 4, 8, 120), e("ex-pullup", 3, 8, 120), e("ex-db-curl", 3, 12, 60))),
                ProgramDayPlan("OHP Heavy", listOf(e("ex-ohp-barbell", 5, 3, 180), e("ex-bench-dumbbell", 3, 10, 90), e("ex-lateral-raise", 4, 15, 60), e("ex-tricep-pushdown", 3, 12, 60)))
            )
        ),
        ProgramTemplate(
            id = "tpl-athlete",
            name = "Athletic Conditioning",
            focus = "Explosive & Core",
            daysPerWeek = 3,
            level = "Intermediate",
            equipmentLabel = "Gym",
            days = listOf(
                ProgramDayPlan("Athletic Mix", listOf(e("ex-kb-swing", 4, 15, 75), e("ex-goblet-squat", 3, 10, 90), e("ex-farmers-carry", 3, 40, 75), e("ex-pullup", 3, 8, 90), e("ex-hanging-knee", 3, 12, 60)))
            )
        )
    )

    fun toRoutines(template: ProgramTemplate): List<RoutineDef> =
        template.days.mapIndexed { idx, day ->
            RoutineDef(
                id = "routine-${template.id}-$idx-${System.currentTimeMillis()}",
                name = day.name,
                folder = template.name,
                isStarter = false,
                exercises = day.exercises.map {
                    RoutineExerciseTarget(
                        exerciseId = it.exerciseId,
                        targetSets = it.sets,
                        targetReps = it.reps,
                        restSeconds = it.restSeconds
                    )
                }
            )
        }

    val starterCircuits: List<CircuitDef> = listOf(
        CircuitDef(
            id = "circuit-tabata",
            name = "Classic Tabata",
            rounds = 8,
            isStarter = true,
            steps = listOf(CircuitStep("s1", "All-out effort", workSeconds = 20, restSeconds = 10))
        ),
        CircuitDef(
            id = "circuit-emom-10",
            name = "EMOM 10",
            rounds = 10,
            isStarter = true,
            steps = listOf(CircuitStep("s1", "Round work", workSeconds = 45, restSeconds = 15))
        ),
        CircuitDef(
            id = "circuit-core-blast",
            name = "Core Circuit",
            rounds = 3,
            isStarter = true,
            steps = listOf(
                CircuitStep("c1", "Plank Hold", workSeconds = 40, restSeconds = 15),
                CircuitStep("c2", "Dead Bug", workSeconds = 40, restSeconds = 15),
                CircuitStep("c3", "Russian Twist", workSeconds = 40, restSeconds = 20)
            )
        )
    )

    val recoveryProtocols: List<RecoveryProtocol> = listOf(
        RecoveryProtocol(
            id = "rec-sauna-15",
            kind = RecoveryKind.SAUNA,
            name = "Sauna 15 min",
            summary = "15 min heat followed by 3 min cool-down.",
            phases = listOf(
                RecoveryPhase("Heat", 900, isHeat = true),
                RecoveryPhase("Cool down", 180)
            )
        ),
        RecoveryProtocol(
            id = "rec-cold-3",
            kind = RecoveryKind.COLD_PLUNGE,
            name = "Cold Plunge 3 min",
            summary = "Controlled 3 min immersion with steady breathing.",
            phases = listOf(
                RecoveryPhase("Immersion", 180, isCold = true),
                RecoveryPhase("Rewarm", 60)
            )
        ),
        RecoveryProtocol(
            id = "rec-contrast-3",
            kind = RecoveryKind.CONTRAST,
            name = "Contrast (3 rounds)",
            summary = "10 min heat, 2 min cold, 2 min rest × 3.",
            phases = buildList {
                repeat(3) { r ->
                    add(RecoveryPhase("Heat ${r + 1}", 600, isHeat = true))
                    add(RecoveryPhase("Cold ${r + 1}", 120, isCold = true))
                    if (r < 2) add(RecoveryPhase("Rest", 120))
                }
            }
        ),
        RecoveryProtocol(
            id = "rec-breath-box",
            kind = RecoveryKind.BREATHWORK,
            name = "Box Breathing (4-4-4-4)",
            summary = "6 calming cycles to drop heart rate post-workout.",
            phases = buildList {
                repeat(6) {
                    add(RecoveryPhase("Inhale", 4))
                    add(RecoveryPhase("Hold", 4))
                    add(RecoveryPhase("Exhale", 4))
                    add(RecoveryPhase("Hold", 4))
                }
            }
        )
    )
}
