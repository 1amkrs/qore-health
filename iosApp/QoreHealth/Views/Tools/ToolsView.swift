import SwiftUI

struct ToolsView: View {
    @Environment(QoreStore.self) private var store
    @State private var showPlateCalc = false

    var body: some View {
        let streak = GymAwardsEngine.computeRestDayAwareStreak(sessions: store.state.gymSessions, plannedRestDays: store.plannedRestDays)
        let awards = GymAwardsEngine.computeAwards(
            sessions: store.state.gymSessions,
            streakDays: streak,
            bodyLogCount: store.state.bodyMeasures.count,
            recoveryCount: store.state.recoverySessions.count,
            journalCount: store.state.journalEntries.count
        )
        let unlocked = awards.filter(\.unlocked).count
        let unit = store.state.weightUnit
        let weightText = store.latestWeightEntry.map {
            String(format: "%.1f %@", GymMath.kgToDisplay($0.value, unit: unit), unit.label)
        }

        NavigationStack {
            List {
                Section("Training") {
                    toolRow("Programs", icon: "list.bullet.clipboard.fill", tint: QoreColors.strength, value: "\(GymProgramsCatalog.templates.count)") {
                        ProgramsListView()
                    }
                    toolRow("Circuits", icon: "timer", tint: QoreColors.distance, value: "\(store.state.circuits.count)") {
                        CircuitsView()
                    }
                    toolRow("Calculators", icon: "function", tint: .blue) {
                        CalculatorsView()
                    }
                    Button {
                        showPlateCalc = true
                        Haptics.selection()
                    } label: {
                        HStack(spacing: 12) {
                            iconBadge("circle.grid.2x2.fill", tint: QoreColors.strength)
                            Text("Plate Loader")
                                .foregroundStyle(Color.primary)
                            Spacer()
                            Image(systemName: "chevron.right")
                                .font(.caption.weight(.semibold))
                                .foregroundStyle(.tertiary)
                        }
                    }
                    .tint(.primary)
                    toolRow("Gyms", icon: "mappin.and.ellipse", tint: QoreColors.steps, value: store.state.customPlaces.isEmpty ? nil : "\(store.state.customPlaces.count)") {
                        PlacesView()
                    }
                }

                Section("Body & Recovery") {
                    toolRow("Body Composition", icon: "scalemass.fill", tint: QoreColors.strength, value: weightText) {
                        BodyCompositionView()
                    }
                    toolRow("Measurements", icon: "ruler.fill", tint: QoreColors.energy, value: store.state.bodyMeasures.isEmpty ? nil : "\(store.state.bodyMeasures.count)") {
                        BodyMeasuresView()
                    }
                    toolRow("Recovery", icon: "wind", tint: .teal) {
                        RecoveryView()
                    }
                    toolRow("Photos", icon: "photo.on.rectangle.angled", tint: QoreColors.heart, value: store.state.progressPhotos.isEmpty ? nil : "\(store.state.progressPhotos.count)") {
                        ProgressPhotosView()
                    }
                    toolRow("Journal", icon: "book.closed.fill", tint: .pink, value: store.state.journalEntries.isEmpty ? nil : "\(store.state.journalEntries.count)") {
                        JournalView()
                    }
                }

                Section("Progress") {
                    toolRow("Awards", icon: "trophy.fill", tint: .yellow, value: "\(unlocked)/\(awards.count)") {
                        AwardsView()
                    }
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle("Tools")
            .sheet(isPresented: $showPlateCalc) {
                PlateCalculatorSheet(targetWeightKg: 60)
                    .presentationDetents([.medium])
            }
        }
    }

    private func toolRow<Dest: View>(
        _ title: String,
        icon: String,
        tint: Color,
        value: String? = nil,
        @ViewBuilder destination: () -> Dest
    ) -> some View {
        NavigationLink(destination: destination) {
            HStack(spacing: 12) {
                iconBadge(icon, tint: tint)
                Text(title)
                Spacer()
                if let value {
                    Text(value)
                        .font(.subheadline.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
            }
        }
    }

    private func iconBadge(_ symbol: String, tint: Color) -> some View {
        Image(systemName: symbol)
            .font(.footnote.weight(.semibold))
            .foregroundStyle(tint)
            .frame(width: 28, height: 28)
            .background(RoundedRectangle(cornerRadius: 7, style: .continuous).fill(tint.opacity(0.15)))
    }
}
