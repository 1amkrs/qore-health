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

        NavigationStack {
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 20) {
                    sectionBlock("Training") {
                        toolTile(title: "Programs", subtitle: "\(GymProgramsCatalog.templates.count) templates", symbol: "list.bullet.clipboard.fill", tint: QoreColors.strength) {
                            ProgramsListView()
                        }
                        toolTile(title: "Circuits", subtitle: "\(store.state.circuits.count) timers", symbol: "timer", tint: QoreColors.distance) {
                            CircuitsView()
                        }
                        toolTile(title: "Calculators", subtitle: "12 formulas", symbol: "function", tint: .blue) {
                            CalculatorsView()
                        }
                        toolTile(title: "Places", subtitle: store.state.customPlaces.isEmpty ? "Bars & plates" : "\(store.state.customPlaces.count) saved", symbol: "mappin.and.ellipse", tint: QoreColors.steps) {
                            PlacesView()
                        }
                    }

                    VStack(alignment: .leading, spacing: 10) {
                        Text("Body & Mind")
                            .sectionHeaderStyle()
                            .padding(.horizontal, 4)

                        NavigationLink {
                            BodyCompositionView()
                        } label: {
                            let unit = store.state.weightUnit
                            let weightSub = store.latestWeightEntry.map {
                                String(format: "Latest: %.1f %@", GymMath.kgToDisplay($0.value, unit: unit), unit.label)
                            } ?? "Smart scale & BIA analysis"
                            HStack(spacing: 12) {
                                Image(systemName: "scalemass.fill")
                                    .font(.title3)
                                    .foregroundStyle(QoreColors.strength)
                                    .frame(width: 42, height: 42)
                                    .background(RoundedRectangle(cornerRadius: 11, style: .continuous).fill(QoreColors.strength.opacity(0.15)))
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Body Composition")
                                        .font(.headline)
                                        .foregroundStyle(.primary)
                                    Text(weightSub)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .font(.caption.weight(.semibold))
                                    .foregroundStyle(.tertiary)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .qoreCard(padding: 14, cornerRadius: 18)
                        }
                        .buttonStyle(.plain)

                        LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                            toolTile(title: "Recovery", subtitle: "Sauna & breath", symbol: "wind", tint: .teal) {
                                RecoveryView()
                            }
                            toolTile(title: "Body", subtitle: store.state.bodyMeasures.isEmpty ? "13 measures" : "\(store.state.bodyMeasures.count) logs", symbol: "figure.arms.open", tint: QoreColors.energy) {
                                BodyMeasuresView()
                            }
                            toolTile(title: "Photos", subtitle: store.state.progressPhotos.isEmpty ? "Timeline" : "\(store.state.progressPhotos.count) photos", symbol: "photo.on.rectangle.angled", tint: QoreColors.heart) {
                                ProgressPhotosView()
                            }
                            toolTile(title: "Journal", subtitle: store.state.journalEntries.isEmpty ? "Notes & tags" : "\(store.state.journalEntries.count) notes", symbol: "book.closed.fill", tint: .pink) {
                                JournalView()
                            }
                        }
                    }

                    sectionBlock("Progress") {
                        toolTile(title: "Awards", subtitle: "\(unlocked)/\(awards.count) medals", symbol: "trophy.fill", tint: .yellow) {
                            AwardsView()
                        }
                        Button {
                            showPlateCalc = true
                            Haptics.selection()
                        } label: {
                            VStack(alignment: .leading, spacing: 14) {
                                HStack {
                                    Image(systemName: "circle.grid.2x2.fill")
                                        .font(.headline)
                                        .foregroundStyle(QoreColors.strength)
                                        .frame(width: 38, height: 38)
                                        .background(RoundedRectangle(cornerRadius: 11, style: .continuous).fill(QoreColors.strength.opacity(0.15)))
                                    Spacer()
                                    Image(systemName: "chevron.right")
                                        .font(.caption.weight(.semibold))
                                        .foregroundStyle(.tertiary)
                                }
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Plate Calc")
                                        .font(.headline)
                                        .foregroundStyle(.primary)
                                    Text("Visual loader")
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .qoreCard(padding: 14, cornerRadius: 18)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.top, 4)
                .padding(.bottom, 96)
            }
            .background(QoreColors.groupedBackground)
            .navigationTitle("Tools")
            .sheet(isPresented: $showPlateCalc) {
                PlateCalculatorSheet(targetWeightKg: 60)
                    .presentationDetents([.medium])
            }
        }
    }

    private func sectionBlock<Content: View>(_ title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(title)
                .sectionHeaderStyle()
                .padding(.horizontal, 4)
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                content()
            }
        }
    }

    private func toolTile<Dest: View>(
        title: String,
        subtitle: String,
        symbol: String,
        tint: Color,
        @ViewBuilder destination: () -> Dest
    ) -> some View {
        NavigationLink(destination: destination) {
            VStack(alignment: .leading, spacing: 14) {
                HStack {
                    Image(systemName: symbol)
                        .font(.headline)
                        .foregroundStyle(tint)
                        .frame(width: 38, height: 38)
                        .background(RoundedRectangle(cornerRadius: 11, style: .continuous).fill(tint.opacity(0.15)))
                    Spacer()
                    Image(systemName: "chevron.right")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.tertiary)
                }
                VStack(alignment: .leading, spacing: 2) {
                    Text(title)
                        .font(.headline)
                        .foregroundStyle(.primary)
                    Text(subtitle)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .qoreCard(padding: 14, cornerRadius: 18)
        }
        .buttonStyle(.plain)
    }
}
