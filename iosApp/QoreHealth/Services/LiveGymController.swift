import AVFoundation
import Foundation
import Observation

@MainActor
@Observable
final class LiveGymController: NSObject, AVSpeechSynthesizerDelegate {
    var session = LiveGymSessionState()
    var lastPrMessage: String?

    weak var store: QoreStore?
    private var timer: Timer?
    private let synthesizer = AVSpeechSynthesizer()
    private var announcedTenSecond = false

    override init() {
        super.init()
        synthesizer.delegate = self
    }

    func restoreDraftIfPresent() {
        if let draft = store?.state.activeGymDraft, draft.isActive {
            session = draft
            startTimer()
            LiveActivityManager.shared.startOrUpdateGym(session, force: true)
        }
    }

    func startEmptySession(title: String = "Strength Session") {
        let now = ProcessInfo.processInfo.systemUptime
        session = LiveGymSessionState(
            isActive: true,
            title: title,
            startedAtEpochMs: DateUtils.nowEpochMs(),
            startedAtUptimeSec: now
        )
        store?.showActiveGymSheet = true
        startTimer()
        persistDraft()
        LiveActivityManager.shared.startOrUpdateGym(session, force: true)
        Haptics.success()
    }

    func startRoutine(_ routine: RoutineDef) {
        guard let store else { return }
        let catalog = store.allExercises
        let priorSessions = store.state.gymSessions
        let entries: [ExerciseLogEntry] = routine.exercises.compactMap { target in
            guard let ex = catalog.first(where: { $0.id == target.exerciseId }) else { return nil }
            let stats = GymMath.computeExerciseStats(exerciseId: ex.id, sessions: priorSessions)
            let prefillWeight = GymMath.snapWeightKg(stats.bestWeightKg ?? 0, unit: store.state.weightUnit)
            let sets = (1...max(1, target.targetSets)).map { num in
                WorkoutSetLog(setNumber: num, type: .working, reps: target.targetReps, weightKg: prefillWeight)
            }
            return ExerciseLogEntry(exerciseId: ex.id, exerciseName: ex.name, primaryMuscle: ex.primaryMuscle, sets: sets, restSeconds: target.restSeconds)
        }
        let now = ProcessInfo.processInfo.systemUptime
        session = LiveGymSessionState(
            isActive: true,
            routineId: routine.id,
            title: routine.name,
            startedAtEpochMs: DateUtils.nowEpochMs(),
            startedAtUptimeSec: now,
            entries: entries
        )
        store.showActiveGymSheet = true
        startTimer()
        persistDraft()
        LiveActivityManager.shared.startOrUpdateGym(session, force: true)
        Haptics.success()
    }

    func startFocusSession(muscles: Set<MuscleGroup>, exercises: [ExerciseDef]) {
        guard !exercises.isEmpty else { return }
        let priorSessions = store?.state.gymSessions ?? []
        let title = muscles.count == 1 ? "\(muscles.first!.displayName) Focus" : "Custom Focus"
        let entries = exercises.map { ex in
            let stats = GymMath.computeExerciseStats(exerciseId: ex.id, sessions: priorSessions)
            let w = GymMath.snapWeightKg(stats.bestWeightKg ?? 0, unit: store?.state.weightUnit ?? .kg)
            let sets = (1...3).map { WorkoutSetLog(setNumber: $0, type: .working, reps: 10, weightKg: w) }
            return ExerciseLogEntry(exerciseId: ex.id, exerciseName: ex.name, primaryMuscle: ex.primaryMuscle, sets: sets, restSeconds: 90)
        }
        let now = ProcessInfo.processInfo.systemUptime
        session = LiveGymSessionState(
            isActive: true,
            title: title,
            startedAtEpochMs: DateUtils.nowEpochMs(),
            startedAtUptimeSec: now,
            entries: entries
        )
        store?.showActiveGymSheet = true
        startTimer()
        persistDraft()
        LiveActivityManager.shared.startOrUpdateGym(session, force: true)
        Haptics.success()
    }

    func addExercise(_ ex: ExerciseDef) {
        let prior = store?.state.gymSessions ?? []
        let stats = GymMath.computeExerciseStats(exerciseId: ex.id, sessions: prior)
        let w = GymMath.snapWeightKg(stats.bestWeightKg ?? 0, unit: store?.state.weightUnit ?? .kg)
        let entry = ExerciseLogEntry(
            exerciseId: ex.id,
            exerciseName: ex.name,
            primaryMuscle: ex.primaryMuscle,
            sets: (1...3).map { WorkoutSetLog(setNumber: $0, type: .working, reps: 10, weightKg: w) },
            restSeconds: session.defaultRestSeconds
        )
        session.entries.append(entry)
        session.activeExerciseIndex = session.entries.count - 1
        persistDraft()
    }

    func swapExercise(at entryIndex: Int, with replacement: ExerciseDef) {
        guard session.entries.indices.contains(entryIndex) else { return }
        session.entries[entryIndex].exerciseId = replacement.id
        session.entries[entryIndex].exerciseName = replacement.name
        session.entries[entryIndex].primaryMuscle = replacement.primaryMuscle
        persistDraft()
    }

    func removeExercise(at entryIndex: Int) {
        guard session.entries.indices.contains(entryIndex) else { return }
        session.entries.remove(at: entryIndex)
        session.activeExerciseIndex = max(0, min(session.activeExerciseIndex, session.entries.count - 1))
        persistDraft()
    }

    func addSet(to entryIndex: Int) {
        guard session.entries.indices.contains(entryIndex) else { return }
        let last = session.entries[entryIndex].sets.last
        let nextNum = session.entries[entryIndex].sets.count + 1
        session.entries[entryIndex].sets.append(WorkoutSetLog(
            setNumber: nextNum,
            type: .working,
            reps: last?.reps ?? 10,
            weightKg: last?.weightKg ?? 0
        ))
        persistDraft()
    }

    func toggleSetCompletion(entryIndex: Int, setIndex: Int) {
        guard session.entries.indices.contains(entryIndex),
              session.entries[entryIndex].sets.indices.contains(setIndex) else { return }
        session.entries[entryIndex].sets[setIndex].completed.toggle()
        let set = session.entries[entryIndex].sets[setIndex]

        if set.completed {
            let exId = session.entries[entryIndex].exerciseId
            let priorBest = GymMath.computeExerciseStats(exerciseId: exId, sessions: store?.state.gymSessions ?? []).bestEstimated1RmKg
            if GymMath.isNewPersonalRecord(candidate: set, priorBest1RmKg: priorBest) {
                session.entries[entryIndex].sets[setIndex].isPr = true
                lastPrMessage = "New PR! \(session.entries[entryIndex].exerciseName)"
                Haptics.success()
                Task { @MainActor in
                    try? await Task.sleep(nanoseconds: 3_000_000_000)
                    self.lastPrMessage = nil
                }
            } else {
                Haptics.medium()
            }
            startRestTimer(seconds: session.entries[entryIndex].restSeconds)
        } else {
            session.entries[entryIndex].sets[setIndex].isPr = false
            Haptics.light()
        }
        persistDraft()
    }

    func cycleSetType(entryIndex: Int, setIndex: Int) {
        guard session.entries.indices.contains(entryIndex),
              session.entries[entryIndex].sets.indices.contains(setIndex) else { return }
        let all = SetType.allCases
        let cur = session.entries[entryIndex].sets[setIndex].type
        let nextIdx = ((all.firstIndex(of: cur) ?? 0) + 1) % all.count
        session.entries[entryIndex].sets[setIndex].type = all[nextIdx]
        Haptics.selection()
        persistDraft()
    }

    func cycleRpe(entryIndex: Int, setIndex: Int) {
        guard session.entries.indices.contains(entryIndex),
              session.entries[entryIndex].sets.indices.contains(setIndex) else { return }
        let steps: [Double?] = [nil, 6, 7, 8, 9, 10]
        let cur = session.entries[entryIndex].sets[setIndex].rpe
        let idx = steps.firstIndex { $0 == cur } ?? 0
        session.entries[entryIndex].sets[setIndex].rpe = steps[(idx + 1) % steps.count]
        Haptics.selection()
        persistDraft()
    }

    func toggleSupersetWithNext(at entryIndex: Int) {
        guard session.entries.indices.contains(entryIndex),
              session.entries.indices.contains(entryIndex + 1) else { return }
        if session.entries[entryIndex].supersetGroupId != nil &&
            session.entries[entryIndex].supersetGroupId == session.entries[entryIndex + 1].supersetGroupId {
            session.entries[entryIndex].supersetGroupId = nil
            session.entries[entryIndex + 1].supersetGroupId = nil
        } else {
            let gid = (session.entries.compactMap(\.supersetGroupId).max() ?? 0) + 1
            session.entries[entryIndex].supersetGroupId = gid
            session.entries[entryIndex + 1].supersetGroupId = gid
        }
        Haptics.selection()
        persistDraft()
    }

    func startRestTimer(seconds: Int) {
        let dur = max(10, seconds)
        session.restTotalSeconds = dur
        session.restRemainingSeconds = dur
        session.restEndsAtWallEpochMs = DateUtils.nowEpochMs() + Int64(dur * 1000)
        session.restRunning = true
        announcedTenSecond = false
        NotificationManager.shared.scheduleRestTimerFinished(inSeconds: dur)
        LiveActivityManager.shared.startOrUpdateGym(session, force: true)
        persistDraft()
    }

    func adjustRestTimer(by delta: Int) {
        guard session.restRunning else { return }
        let newRem = max(5, session.restRemainingSeconds + delta)
        session.restRemainingSeconds = newRem
        session.restTotalSeconds = max(session.restTotalSeconds, newRem)
        session.restEndsAtWallEpochMs = DateUtils.nowEpochMs() + Int64(newRem * 1000)
        NotificationManager.shared.scheduleRestTimerFinished(inSeconds: newRem)
        Haptics.selection()
        LiveActivityManager.shared.startOrUpdateGym(session, force: true)
        persistDraft()
    }

    func skipRestTimer() {
        session.restRunning = false
        session.restRemainingSeconds = 0
        session.restEndsAtWallEpochMs = nil
        NotificationManager.shared.cancelRestTimer()
        Haptics.light()
        LiveActivityManager.shared.startOrUpdateGym(session, force: true)
        persistDraft()
    }

    func finishSession(notes: String = "") {
        stopTimer()
        NotificationManager.shared.cancelRestTimer()

        let durationMin = max(1, Int((Double(session.elapsedMs) / 60_000.0).rounded()))
        let vol = GymMath.sessionVolumeKg(session.entries)
        let sets = GymMath.completedWorkingSets(session.entries)
        let prs = session.entries.reduce(0) { acc, e in acc + e.sets.filter(\.isPr).count }

        let record = GymSessionRecord(
            workoutId: "gym-\(session.startedAtEpochMs)",
            title: session.title,
            startedAtEpochMs: session.startedAtEpochMs,
            durationMinutes: durationMin,
            entries: session.entries,
            totalVolumeKg: vol,
            totalSets: sets,
            prCount: prs,
            notes: notes,
            routineId: session.routineId
        )
        store?.saveGymSession(record)
        store?.state.activeGymDraft = nil
        store?.save()
        store?.showActiveGymSheet = false
        store?.showToast("Saved \(record.title) · \(sets) sets")
        LiveActivityManager.shared.endAllGymActivities()
        session = LiveGymSessionState()
        Haptics.success()
    }

    func discardSession() {
        stopTimer()
        NotificationManager.shared.cancelRestTimer()
        store?.state.activeGymDraft = nil
        store?.save()
        store?.showActiveGymSheet = false
        LiveActivityManager.shared.endAllGymActivities()
        session = LiveGymSessionState()
    }

    private func startTimer() {
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
            Task { @MainActor in
                self?.tick()
            }
        }
    }

    private func stopTimer() {
        timer?.invalidate()
        timer = nil
    }

    private func tick() {
        guard session.isActive else { return }
        let now = ProcessInfo.processInfo.systemUptime
        if !session.isPaused {
            let activeSec = max(0, now - session.startedAtUptimeSec - session.pausedTotalSec)
            session.elapsedMs = Int64(activeSec * 1000.0)
        }
        if session.restRunning, let endWall = session.restEndsAtWallEpochMs {
            let rem = max(0, Int(((Double(endWall - DateUtils.nowEpochMs())) / 1000.0).rounded(.up)))
            session.restRemainingSeconds = rem
            if rem == 10 && !announcedTenSecond && (store?.state.voiceCoachEnabled == true) {
                announcedTenSecond = true
                speak("Ten seconds left")
            }
            if rem <= 0 {
                session.restRunning = false
                session.restEndsAtWallEpochMs = nil
                Haptics.warning()
                LiveActivityManager.shared.startOrUpdateGym(session, force: true)
                if store?.state.voiceCoachEnabled == true {
                    speak("Rest complete. Next set.")
                }
            }
        }
        LiveActivityManager.shared.startOrUpdateGym(session)
    }

    private func speak(_ text: String) {
        let audioSession = AVAudioSession.sharedInstance()
        try? audioSession.setCategory(
            .playback,
            mode: .voicePrompt,
            options: [.duckOthers, .interruptSpokenAudioAndMixWithOthers]
        )
        try? audioSession.setActive(true)
        let utterance = AVSpeechUtterance(string: text)
        utterance.rate = 0.52
        synthesizer.speak(utterance)
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        if !synthesizer.isSpeaking {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
    }

    nonisolated func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didCancel utterance: AVSpeechUtterance) {
        if !synthesizer.isSpeaking {
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        }
    }

    private func persistDraft() {
        store?.state.activeGymDraft = session
        store?.save()
    }
}
