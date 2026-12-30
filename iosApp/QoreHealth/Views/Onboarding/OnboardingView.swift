import SwiftUI

struct OnboardingView: View {
    @Environment(QoreStore.self) private var store
    @State private var page = 0
    @State private var userName = ""
    @State private var stepGoal: Double = 10_000

    var body: some View {
        VStack(spacing: 0) {
            TabView(selection: $page) {
                onboardingPage(
                    icon: "heart.text.square.fill",
                    tint: QoreColors.heart,
                    title: "Welcome to Qore Health",
                    subtitle: "Track daily activity, heart health, sleep, and strength training all in one calm place."
                )
                .tag(0)

                onboardingPage(
                    icon: "lock.shield.fill",
                    tint: QoreColors.steps,
                    title: "Private by Default",
                    subtitle: "No account or cloud required. Your health data stays on your iPhone."
                )
                .tag(1)

                onboardingPage(
                    icon: "sensor.tag.radiowaves.forward.fill",
                    tint: QoreColors.distance,
                    title: "Bands & Scales",
                    subtitle: "Connects with Pebble Qore bands, smart scales, and Bluetooth heart rate sensors."
                )
                .tag(2)

                VStack(spacing: 24) {
                    ZStack {
                        Circle()
                            .fill(QoreColors.lime)
                            .frame(width: 112, height: 112)
                        Image(systemName: "figure.strengthtraining.traditional")
                            .font(.system(size: 50, weight: .semibold))
                            .foregroundStyle(QoreColors.onLime)
                    }

                    VStack(spacing: 8) {
                        Text("Make It Yours")
                            .font(.largeTitle.bold())
                        Text("Set your display name and daily step goal. You can change these anytime in Settings.")
                            .font(.body)
                            .foregroundStyle(.secondary)
                            .multilineTextAlignment(.center)
                    }

                    VStack(spacing: 16) {
                        TextField("Your name", text: $userName)
                            .textContentType(.givenName)
                            .padding(14)
                            .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14, style: .continuous))

                        HStack {
                            Text("Units")
                                .font(.subheadline.weight(.semibold))
                            Spacer()
                            Picker("Units", selection: Binding(
                                get: { store.state.weightUnit },
                                set: { store.state.weightUnit = $0 }
                            )) {
                                Text("KG · km").tag(WeightUnit.kg)
                                Text("LB · mi").tag(WeightUnit.lb)
                            }
                            .pickerStyle(.segmented)
                            .frame(width: 164)
                        }
                        .padding(14)
                        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14, style: .continuous))

                        VStack(alignment: .leading, spacing: 8) {
                            HStack {
                                Text("Daily Step Goal")
                                    .font(.subheadline.weight(.semibold))
                                Spacer()
                                Text(DateUtils.formatSteps(Int(stepGoal)))
                                    .font(.subheadline.weight(.bold).monospacedDigit())
                                    .foregroundStyle(QoreColors.steps)
                            }
                            Slider(value: $stepGoal, in: 2_000...25_000, step: 500)
                                .tint(QoreColors.steps)
                        }
                        .padding(14)
                        .background(Color(.secondarySystemGroupedBackground), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }
                    .padding(.top, 8)
                }
                .padding(.horizontal, 28)
                .tag(3)
            }
            .tabViewStyle(.page(indexDisplayMode: .always))
            .indexViewStyle(.page(backgroundDisplayMode: .interactive))

            VStack(spacing: 12) {
                Button {
                    Haptics.medium()
                    if page < 3 {
                        withAnimation { page += 1 }
                    } else {
                        let trimmed = userName.trimmingCharacters(in: .whitespacesAndNewlines)
                        if !trimmed.isEmpty {
                            store.state.goals.userName = trimmed
                        } else if store.state.goals.userName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                            store.state.goals.userName = "Friend"
                        }
                        store.state.goals.dailySteps = Int(stepGoal)
                        store.state.hasCompletedOnboarding = true
                        store.save()
                    }
                } label: {
                    Text(page < 3 ? "Continue" : "Get Started")
                        .font(.headline)
                        .foregroundStyle(QoreColors.onLime)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 6)
                }
                .buttonStyle(.borderedProminent)
                .tint(QoreColors.lime)
                .controlSize(.large)

                if page < 3 {
                    Button("Skip") {
                        store.state.hasCompletedOnboarding = true
                        store.save()
                    }
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                }
            }
            .padding(.horizontal, 24)
            .padding(.bottom, 28)
            .padding(.top, 12)
        }
        .background(QoreColors.groupedBackground.ignoresSafeArea())
        .onAppear {
            if userName.isEmpty && store.state.goals.userName != "Friend" {
                userName = store.state.goals.userName
            }
            stepGoal = Double(store.state.goals.dailySteps)
        }
    }

    private func onboardingPage(icon: String, tint: Color, title: String, subtitle: String) -> some View {
        VStack(spacing: 22) {
            ZStack {
                Circle()
                    .fill(tint.opacity(0.14))
                    .frame(width: 124, height: 124)
                Image(systemName: icon)
                    .font(.system(size: 54))
                    .foregroundStyle(tint)
            }
            VStack(spacing: 10) {
                Text(title)
                    .font(.largeTitle.bold())
                    .multilineTextAlignment(.center)
                Text(subtitle)
                    .font(.body)
                    .foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
            }
        }
        .padding(.horizontal, 32)
    }
}
