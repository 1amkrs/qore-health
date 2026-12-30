import SwiftUI

struct NutritionView: View {
    @Environment(QoreStore.self) private var store

    @State private var selectedSlot: MealSlot = .lunch
    @State private var foodName = ""
    @State private var kcalText = ""
    @State private var proteinText = ""
    @State private var carbsText = ""
    @State private var fatText = ""
    @State private var pasteText = ""
    @State private var suppName = ""
    @State private var suppDose = ""
    @State private var suppStockText = "30"

    var body: some View {
        let summary = store.todayNutritionSummary
        let logs = store.todayNutritionLogs

        ScrollView {
            LazyVStack(spacing: 14) {
                summaryCard(summary)
                fastingCard
                pasteParserCard
                manualEntryCard
                if !logs.isEmpty {
                    foodLogsCard(logs)
                }
                supplementsCard
            }
            .padding(.horizontal, 16)
            .padding(.top, 8)
            .padding(.bottom, 108)
        }
        .background(QoreCanvasBackground(tint: QoreColors.steps))
        .navigationTitle("Nutrition")
        .qoreNumericDoneToolbar()
        .onAppear {
            store.ensureSupplementsRolledOver()
        }
    }

    // MARK: - Today Summary & Hydration

    private func summaryCard(_ summary: NutritionSummary) -> some View {
        let macroTotal = max(1.0, summary.proteinGrams + summary.carbsGrams + summary.fatGrams)
        return VStack(alignment: .leading, spacing: 14) {
            HStack(alignment: .firstTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("TODAY'S INTAKE")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(.secondary)
                    HStack(alignment: .firstTextBaseline, spacing: 4) {
                        Text("\(summary.caloriesKcal)")
                            .font(.system(size: 36, weight: .bold, design: .rounded))
                            .monospacedDigit()
                        Text("kcal")
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.secondary)
                    }
                }
                Spacer()
                VStack(alignment: .trailing, spacing: 2) {
                    Text("WATER")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)
                    Text("\(summary.waterMl) mL")
                        .font(.headline.monospacedDigit())
                        .foregroundStyle(QoreColors.distance)
                }
            }

            HStack(spacing: 10) {
                macroTile("Protein", grams: summary.proteinGrams, fraction: summary.proteinGrams / macroTotal, tint: QoreColors.heart)
                macroTile("Carbs", grams: summary.carbsGrams, fraction: summary.carbsGrams / macroTotal, tint: QoreColors.energy)
                macroTile("Fat", grams: summary.fatGrams, fraction: summary.fatGrams / macroTotal, tint: QoreColors.distance)
            }

            HStack(spacing: 8) {
                ForEach([250, 500, -250], id: \.self) { ml in
                    Button {
                        store.addWater(ml: ml)
                        Haptics.light()
                    } label: {
                        Text("\(ml > 0 ? "+" : "")\(ml) mL")
                            .font(.caption.weight(.semibold).monospacedDigit())
                            .foregroundStyle(ml > 0 ? QoreColors.distance : .secondary)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 8)
                            .background(Capsule().fill(QoreColors.elevatedBackground))
                    }
                    .buttonStyle(QorePressButtonStyle())
                }
            }
        }
        .qoreHeroCard(tint: QoreColors.steps, padding: 18, cornerRadius: 22)
    }

    private func macroTile(_ title: String, grams: Double, fraction: Double, tint: Color) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title)
                .font(.caption2.weight(.semibold))
                .foregroundStyle(.secondary)
            Text("\(Int(grams.rounded()))g")
                .font(.subheadline.weight(.bold).monospacedDigit())
                .foregroundStyle(.primary)
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(tint.opacity(0.18))
                    Capsule()
                        .fill(tint)
                        .frame(width: max(0, geo.size.width * min(1, max(0, fraction))))
                }
            }
            .frame(height: 5)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(QoreColors.elevatedBackground, in: RoundedRectangle(cornerRadius: 12, style: .continuous))
    }

    // MARK: - Fasting Timer

    private var fastingCard: some View {
        TimelineView(.periodic(from: .now, by: 60)) { context in
            let startMs = store.state.fastingStartEpochMs
            let statusText: String = {
                guard let startMs else { return "Not fasting" }
                let elapsedMin = max(0, Int((Int64(context.date.timeIntervalSince1970 * 1000) - startMs) / 60_000))
                let hours = elapsedMin / 60
                let mins = elapsedMin % 60
                return "\(hours)h \(mins)m elapsed"
            }()

            HStack(spacing: 12) {
                QoreIconBadge(systemImage: "clock.fill", tint: startMs == nil ? .secondary : QoreColors.sleep, size: 38, iconSize: 16, cornerRadius: 11)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Fasting Timer")
                        .font(.headline)
                    Text(statusText)
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(.secondary)
                }
                Spacer()
                Button {
                    store.setFastingStart(startMs == nil ? DateUtils.nowEpochMs() : nil)
                    Haptics.medium()
                } label: {
                    Text(startMs == nil ? "Start" : "End")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(startMs == nil ? QoreColors.onLime : .primary)
                        .padding(.horizontal, 16)
                        .padding(.vertical, 8)
                        .background(Capsule().fill(startMs == nil ? QoreColors.lime : QoreColors.elevatedBackground))
                }
                .buttonStyle(QorePressButtonStyle())
            }
            .qoreCard(padding: 15, cornerRadius: 20)
        }
    }

    // MARK: - Offline Meal Paste Parser

    private var pasteParserCard: some View {
        VStack(alignment: .leading, spacing: 10) {
            HStack(spacing: 8) {
                QoreIconBadge(systemImage: "doc.on.clipboard.fill", tint: QoreColors.strength, size: 28, iconSize: 13, cornerRadius: 8)
                Text("Quick Paste (Offline)")
                    .font(.subheadline.weight(.semibold))
                Spacer()
                Text(selectedSlot.displayName)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(.secondary)
            }

            TextField(
                "Chicken bowl: 540 kcal, 45g protein, 50g carbs, 16g fat",
                text: $pasteText,
                axis: .vertical
            )
            .lineLimit(2...4)
            .font(.subheadline)
            .padding(12)
            .background(QoreColors.elevatedBackground, in: RoundedRectangle(cornerRadius: 12, style: .continuous))

            Button {
                store.parseAndAddMealText(pasteText, slot: selectedSlot)
                pasteText = ""
                Haptics.success()
            } label: {
                Text("Parse & Add to \(selectedSlot.displayName)")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(QoreColors.onLime)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(QoreColors.lime))
            }
            .buttonStyle(QorePressButtonStyle())
            .disabled(pasteText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            .opacity(pasteText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? 0.45 : 1)
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    // MARK: - Manual Food Entry

    private var manualEntryCard: some View {
        let canAdd = !foodName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty && (Int(kcalText) ?? 0) > 0

        return VStack(alignment: .leading, spacing: 12) {
            Text("Log Food")
                .font(.headline)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(MealSlot.allCases) { slot in
                        Button {
                            selectedSlot = slot
                            Haptics.selection()
                        } label: {
                            HStack(spacing: 5) {
                                Image(systemName: slot.sfSymbol)
                                    .font(.caption2)
                                Text(slot.displayName)
                                    .font(.caption.weight(.semibold))
                            }
                            .foregroundStyle(selectedSlot == slot ? QoreColors.onLime : .primary)
                            .padding(.horizontal, 12)
                            .padding(.vertical, 7)
                            .background(Capsule().fill(selectedSlot == slot ? QoreColors.lime : QoreColors.elevatedBackground))
                        }
                        .buttonStyle(.plain)
                    }
                }
            }

            TextField("Food name", text: $foodName)
                .font(.subheadline)
                .padding(12)
                .background(QoreColors.elevatedBackground, in: RoundedRectangle(cornerRadius: 12, style: .continuous))

            HStack(spacing: 8) {
                macroInput("kcal", text: $kcalText, keyboard: .numberPad)
                macroInput("P (g)", text: $proteinText, keyboard: .decimalPad)
                macroInput("C (g)", text: $carbsText, keyboard: .decimalPad)
                macroInput("F (g)", text: $fatText, keyboard: .decimalPad)
            }

            Button {
                let kcal = Int(kcalText) ?? 0
                store.addNutritionFood(
                    name: foodName,
                    slot: selectedSlot,
                    caloriesKcal: kcal,
                    proteinGrams: Double(proteinText) ?? 0,
                    carbsGrams: Double(carbsText) ?? 0,
                    fatGrams: Double(fatText) ?? 0
                )
                foodName = ""
                kcalText = ""
                proteinText = ""
                carbsText = ""
                fatText = ""
                Haptics.success()
            } label: {
                Text("Add to \(selectedSlot.displayName)")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(QoreColors.onLime)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(QoreColors.lime))
            }
            .buttonStyle(QorePressButtonStyle())
            .disabled(!canAdd)
            .opacity(canAdd ? 1 : 0.45)
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    private func macroInput(_ label: String, text: Binding<String>, keyboard: UIKeyboardType) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label)
                .font(.caption2.weight(.semibold))
                .foregroundStyle(.secondary)
            TextField("0", text: text)
                .keyboardType(keyboard)
                .font(.subheadline.monospacedDigit())
                .padding(.horizontal, 10)
                .padding(.vertical, 8)
                .background(QoreColors.elevatedBackground, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
        }
    }

    // MARK: - Today's Food Log

    private func foodLogsCard(_ logs: [NutritionFoodLog]) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Today's Entries")
                .font(.headline)

            ForEach(Array(logs.enumerated()), id: \.element.id) { idx, entry in
                if idx > 0 { Divider() }
                HStack(spacing: 10) {
                    QoreIconBadge(systemImage: entry.slot.sfSymbol, tint: QoreColors.steps, size: 30, iconSize: 13, cornerRadius: 8)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(entry.name)
                            .font(.subheadline.weight(.semibold))
                            .lineLimit(1)
                        Text("\(entry.slot.displayName) · P \(Int(entry.proteinGrams.rounded()))g · C \(Int(entry.carbsGrams.rounded()))g · F \(Int(entry.fatGrams.rounded()))g")
                            .font(.caption2.monospacedDigit())
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    Text("\(entry.caloriesKcal) kcal")
                        .font(.subheadline.weight(.bold).monospacedDigit())
                    Button {
                        store.deleteNutritionFood(entry.id)
                        Haptics.light()
                    } label: {
                        Image(systemName: "trash")
                            .font(.caption)
                            .foregroundStyle(.red)
                            .padding(6)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Delete \(entry.name)")
                }
            }
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }

    // MARK: - Supplements

    private var supplementsCard: some View {
        let canAddSupp = !suppName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty

        return VStack(alignment: .leading, spacing: 12) {
            Text("Supplements")
                .font(.headline)

            if store.state.supplements.isEmpty {
                Text("No supplements tracked yet.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else {
                ForEach(Array(store.state.supplements.enumerated()), id: \.element.id) { idx, supp in
                    if idx > 0 { Divider() }
                    HStack(spacing: 10) {
                        Button {
                            store.toggleSupplement(supp.id)
                            Haptics.selection()
                        } label: {
                            Image(systemName: supp.takenToday ? "checkmark.circle.fill" : "circle")
                                .font(.title3)
                                .foregroundStyle(supp.takenToday ? QoreColors.steps : .secondary)
                        }
                        .buttonStyle(.plain)

                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(supp.name) · \(supp.doseLabel)")
                                .font(.subheadline.weight(.semibold))
                                .strikethrough(supp.takenToday)
                            Text("Stock left: \(supp.stockCount)")
                                .font(.caption2.monospacedDigit())
                                .foregroundStyle(supp.stockCount <= 5 ? .orange : .secondary)
                        }
                        Spacer()
                        Button {
                            store.deleteSupplement(supp.id)
                            Haptics.light()
                        } label: {
                            Image(systemName: "trash")
                                .font(.caption)
                                .foregroundStyle(.red)
                                .padding(6)
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel("Delete \(supp.name)")
                    }
                }
            }

            HStack(spacing: 8) {
                TextField("Supplement", text: $suppName)
                    .font(.subheadline)
                    .padding(10)
                    .background(QoreColors.elevatedBackground, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                TextField("Dose", text: $suppDose)
                    .font(.subheadline)
                    .frame(width: 84)
                    .padding(10)
                    .background(QoreColors.elevatedBackground, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                TextField("Qty", text: $suppStockText)
                    .keyboardType(.numberPad)
                    .font(.subheadline.monospacedDigit())
                    .frame(width: 56)
                    .padding(10)
                    .background(QoreColors.elevatedBackground, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
            }

            Button {
                store.saveSupplement(
                    name: suppName,
                    doseLabel: suppDose,
                    stockCount: Int(suppStockText) ?? 30
                )
                suppName = ""
                suppDose = ""
                suppStockText = "30"
                Haptics.success()
            } label: {
                Text("Add Supplement")
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.primary)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(Capsule().fill(QoreColors.elevatedBackground))
            }
            .buttonStyle(QorePressButtonStyle())
            .disabled(!canAddSupp)
            .opacity(canAddSupp ? 1 : 0.45)
        }
        .qoreCard(padding: 16, cornerRadius: 20)
    }
}
