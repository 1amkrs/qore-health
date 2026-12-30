import SwiftUI

struct ToolsView: View {
    @Environment(QoreStore.self) private var store
    @Environment(LiveGymController.self) private var gym
    @Environment(LiveWorkoutController.self) private var workout
    @State private var showPlateCalc = false

    private var weightTrendValues: [Double] {
        store.state.bodyMeasures
            .filter { $0.key == .weight }
            .sorted { $0.dateEpochMs < $1.dateEpochMs }
            .suffix(12)
            .map { GymMath.kgToDisplay($0.value, unit: store.state.weightUnit) }
    }

    var body: some View {
        let streak = GymAwardsEngine.computeRestDayAwareStreak(sessions: store.state.gymSessions, plannedRestDays: store.plannedRestDays)
        let awards = GymAwardsEngine.computeAwards(
            sessions: store.state.gymSessions,
            streakDays: streak,
            bodyLogCount: store.state.bodyMeasures.count,
            recoveryCount: store.state.recoverySessions.count,
            journalCount: store.state.journalEntries.count
        )
        let level = GymAwardsEngine.computeLevel(
            totalSessions: store.state.gymSessions.count,
            totalSets: store.state.gymSessions.reduce(0) { $0 + $1.totalSets },
            totalPrs: store.state.gymSessions.reduce(0) { $0 + $1.prCount },
            streakDays: streak
        )
        let unlocked = awards.filter(\.unlocked).count
        let report = store.latestBodyCompositionReport()
        let unit = store.state.weightUnit
        let weightText = store.latestWeightEntry.map {
            String(format: "%.1f %@", GymMath.kgToDisplay($0.value, unit: unit), unit.label)
        } ?? "Log Weight"

        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 14) {
                    // 1. Featured Body Composition Showcase Card
                    NavigationLink {
                        BodyCompositionView()
                    } label: {
                        HStack(spacing: 14) {
                            VStack(alignment: .leading, spacing: 6) {
                                HStack(spacing: 6) {
                                    QoreIconBadge(systemImage: "scalemass.fill", tint: QoreColors.strength, size: 28, iconSize: 13, cornerRadius: 8)
                                    Text("Body Composition")
                                        .font(.subheadline.weight(.semibold))
                                        .foregroundStyle(.primary)
                                }
                                Text(weightText)
                                    .font(.system(size: 30, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                    .foregroundStyle(.primary)
                                if let r = report {
                                    Text(String(format: "%.1f%% fat · %.1f %@ muscle", r.bodyFatPercent, GymMath.kgToDisplay(r.muscleMassKg, unit: unit), unit.label))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                } else {
                                    Text("Weigh in")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            Spacer(minLength: 4)
                            if let r = report {
                                ScoreArcGauge(score: r.bodyScore, subtitle: r.bodyScoreLabel, tint: QoreColors.strength, size: 78, lineWidth: 6.5)
                            } else if weightTrendValues.count >= 2 {
                                MiniSparkline(values: weightTrendValues, tint: QoreColors.strength)
                                    .frame(width: 82, height: 48)
                            } else {
                                Image(systemName: "chevron.right")
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundStyle(.tertiary)
                            }
                        }
                        .qoreHeroCard(tint: QoreColors.strength, padding: 18, cornerRadius: 24)
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // 2. Featured 3D Medals & Level Showcase Card
                    NavigationLink {
                        AwardsView()
                    } label: {
                        HStack(spacing: 14) {
                            // Overlapping miniature unlocked metallic medals!
                            let showcase = Array(awards.sorted { $0.unlocked && !$1.unlocked }.prefix(3))
                            ZStack {
                                ForEach(Array(showcase.enumerated()), id: \.element.id) { idx, badge in
                                    Medal3DView(badge: badge, size: 46)
                                        .offset(x: CGFloat(idx) * 20)
                                }
                            }
                            .frame(width: 88, height: 50, alignment: .leading)

                            VStack(alignment: .leading, spacing: 5) {
                                HStack {
                                    Text("Awards · Level \(level.level)")
                                        .font(.headline)
                                        .foregroundStyle(.primary)
                                    Spacer()
                                    Text("\(unlocked)/\(awards.count)")
                                        .font(.caption.weight(.bold).monospacedDigit())
                                        .foregroundStyle(QoreColors.gold)
                                }
                                ProgressView(value: Double(min(max(0, level.xpIntoLevel), max(1, level.xpForNextLevel))), total: Double(max(1, level.xpForNextLevel)))
                                    .tint(QoreColors.gold)
                                Text("\(level.totalXp.formatted(.number)) XP · \(level.xpForNextLevel - level.xpIntoLevel) to Lvl \(level.level + 1)")
                                    .font(.caption2)
                                    .foregroundStyle(.secondary)
                            }
                        }
                        .qoreHeroCard(tint: QoreColors.gold, padding: 16, cornerRadius: 22)
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // 3. Bento Tool Grid (Training)
                    sectionLabel("Training")
                    LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                        bentoNavTile(
                            title: "Programs",
                            subtitle: "\(GymProgramsCatalog.templates.count) plans",
                            icon: "list.bullet.clipboard.fill",
                            tint: QoreColors.strength,
                            badge: "Plans"
                        ) { ProgramsListView() }

                        bentoNavTile(
                            title: "Circuits",
                            subtitle: "\(store.state.circuits.count) timers",
                            icon: "timer",
                            tint: QoreColors.distance,
                            badge: "HIIT"
                        ) { CircuitsView() }

                        bentoNavTile(
                            title: "Calculators",
                            subtitle: "12 tools",
                            icon: "function",
                            tint: .cyan,
                            badge: "Form"
                        ) { CalculatorsView() }

                        Button {
                            showPlateCalc = true
                            Haptics.selection()
                        } label: {
                            bentoTileBody(
                                title: "Plate Loader",
                                subtitle: "Barbell",
                                icon: "circle.grid.2x2.fill",
                                tint: QoreColors.strength,
                                badge: unit.rawValue
                            )
                        }
                        .buttonStyle(QorePressButtonStyle())
                    }

                    // 4. Bento Tool Grid (Body & Recovery)
                    sectionLabel("Body & Recovery")
                    LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                        bentoNavTile(
                            title: "Recovery",
                            subtitle: "Sauna · Cold",
                            icon: "wind",
                            tint: .teal,
                            badge: store.state.recoverySessions.isEmpty ? nil : "\(store.state.recoverySessions.count)"
                        ) { RecoveryView() }

                        bentoNavTile(
                            title: "Measurements",
                            subtitle: store.state.bodyMeasures.isEmpty ? "Log" : "\(store.state.bodyMeasures.count) logs",
                            icon: "ruler.fill",
                            tint: QoreColors.energy,
                            sparkline: weightTrendValues.count >= 2 ? weightTrendValues : nil
                        ) { BodyMeasuresView() }

                        bentoNavTile(
                            title: "Gyms",
                            subtitle: store.activePlace?.name ?? "Bars & gear",
                            icon: "mappin.and.ellipse",
                            tint: QoreColors.steps,
                            badge: store.state.customPlaces.isEmpty ? nil : "\(store.state.customPlaces.count)"
                        ) { PlacesView() }

                        bentoNavTile(
                            title: "Photos",
                            subtitle: "Private",
                            icon: "photo.on.rectangle.angled",
                            tint: QoreColors.heart,
                            badge: store.state.progressPhotos.isEmpty ? nil : "\(store.state.progressPhotos.count)"
                        ) { ProgressPhotosView() }
                    }

                    // 5. Full-width Nutrition Strip Card (Beta)
                    NavigationLink {
                        NutritionView()
                    } label: {
                        let nutSummary = store.todayNutritionSummary
                        HStack(spacing: 14) {
                            QoreIconBadge(systemImage: "fork.knife", tint: QoreColors.steps, size: 42, iconSize: 18, cornerRadius: 12)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Nutrition")
                                    .font(.headline)
                                    .foregroundStyle(.primary)
                                Text(nutSummary.caloriesKcal > 0 || nutSummary.waterMl > 0
                                     ? "\(nutSummary.caloriesKcal) kcal · \(nutSummary.waterMl) mL"
                                     : "Meals, water & fasting")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                            }
                            Spacer()
                            MetricPillBadge(text: "Beta", color: QoreColors.steps)
                            Image(systemName: "chevron.right")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(.tertiary)
                        }
                        .qoreCard(padding: 15, cornerRadius: 20, tint: QoreColors.steps)
                    }
                    .buttonStyle(QorePressButtonStyle())

                    // 6. Full-width Journal Strip Card
                    NavigationLink {
                        JournalView()
                    } label: {
                        HStack(spacing: 14) {
                            QoreIconBadge(systemImage: "book.closed.fill", tint: .pink, size: 42, iconSize: 18, cornerRadius: 12)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Journal")
                                    .font(.headline)
                                    .foregroundStyle(.primary)
                                Text(store.state.journalEntries.first?.title ?? "Notes")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                    .lineLimit(1)
                            }
                            Spacer()
                            if !store.state.journalEntries.isEmpty {
                                MetricPillBadge(text: "\(store.state.journalEntries.count)", color: .pink)
                            }
                            Image(systemName: "chevron.right")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(.tertiary)
                        }
                        .qoreCard(padding: 15, cornerRadius: 20, tint: .pink)
                    }
                    .buttonStyle(QorePressButtonStyle())
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 108)
            }
            .background(QoreCanvasBackground(tint: QoreColors.sleep))
            .navigationTitle("Tools")
            .sheet(isPresented: $showPlateCalc) {
                PlateCalculatorSheet(targetWeightKg: 60)
                    .presentationDetents([.medium])
            }
        }
    }

    private func sectionLabel(_ title: String) -> some View {
        Text(title)
            .font(.title3.bold())
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 4)
            .padding(.top, 6)
    }

    private func bentoNavTile<Dest: View>(
        title: String,
        subtitle: String,
        icon: String,
        tint: Color,
        badge: String? = nil,
        sparkline: [Double]? = nil,
        @ViewBuilder destination: () -> Dest
    ) -> some View {
        NavigationLink(destination: destination) {
            bentoTileBody(title: title, subtitle: subtitle, icon: icon, tint: tint, badge: badge, sparkline: sparkline)
        }
        .buttonStyle(QorePressButtonStyle())
    }

    private func bentoTileBody(
        title: String,
        subtitle: String,
        icon: String,
        tint: Color,
        badge: String? = nil,
        sparkline: [Double]? = nil
    ) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack {
                QoreIconBadge(systemImage: icon, tint: tint, size: 38, iconSize: 17, cornerRadius: 11)
                Spacer()
                if let badge {
                    Text(badge)
                        .font(.caption2.weight(.bold).monospacedDigit())
                        .foregroundStyle(tint)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(Capsule().fill(tint.opacity(0.15)))
                }
            }
            if let sparkline, sparkline.count >= 2 {
                MiniSparkline(values: sparkline, tint: tint, lineWidth: 1.8, showEndDot: true)
                    .frame(height: 22)
            } else {
                Spacer(minLength: 4)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.headline)
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            }
        }
        .frame(maxWidth: .infinity, minHeight: 122, alignment: .leading)
        .qoreCard(padding: 15, cornerRadius: 20, tint: tint)
    }
}
