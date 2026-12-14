import SwiftUI
import UIKit

struct InstallTestView: View {
    @State private var tapCount = 0

    private var hasCheckedButton: Bool { tapCount > 0 }
    private let accent = Color(red: 0.22, green: 0.36, blue: 0.92)

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 28) {
                HStack {
                    Text("NATRO")
                        .font(.headline)
                        .tracking(3)
                    Spacer()
                    Image(systemName: "iphone")
                        .font(.title2)
                        .accessibilityHidden(true)
                }
                .foregroundColor(accent)

                VStack(alignment: .leading, spacing: 12) {
                    Text("Тест установки IPA")
                        .font(.system(.largeTitle, design: .rounded).weight(.bold))
                        .fixedSize(horizontal: false, vertical: true)
                        .accessibilityAddTraits(.isHeader)

                    Text("Нажмите кнопку и проверьте, меняется ли счётчик.")
                        .font(.body)
                        .foregroundColor(.secondary)
                        .fixedSize(horizontal: false, vertical: true)
                }

                VStack(alignment: .leading, spacing: 20) {
                    HStack(alignment: .top, spacing: 14) {
                        Image(systemName: hasCheckedButton ? "checkmark.circle.fill" : "play.circle.fill")
                            .font(.system(size: 32))
                            .foregroundColor(hasCheckedButton ? .green : accent)
                            .accessibilityHidden(true)

                        VStack(alignment: .leading, spacing: 6) {
                            Text(hasCheckedButton ? "Кнопка работает" : "Приложение запущено")
                                .font(.headline)
                                .fixedSize(horizontal: false, vertical: true)
                                .accessibilityIdentifier("install-test-status")

                            Text(hasCheckedButton ? "Нажатие получено." : "Можно начать проверку.")
                                .font(.subheadline)
                                .foregroundColor(.secondary)
                        }
                    }

                    Divider()

                    HStack {
                        Text("Нажатий")
                            .foregroundColor(.secondary)
                        Spacer()
                        Text("\(tapCount)")
                            .font(.system(.title2, design: .rounded).weight(.semibold))
                            .monospacedDigit()
                            .accessibilityIdentifier("install-test-count")
                    }
                    .accessibilityElement(children: .combine)
                }
                .padding(24)
                .background(
                    RoundedRectangle(cornerRadius: 24, style: .continuous)
                        .fill(Color(uiColor: .secondarySystemGroupedBackground))
                )

                Button {
                    withAnimation(.easeInOut(duration: 0.2)) {
                        tapCount += 1
                    }
                } label: {
                    Text("Проверить кнопку")
                        .font(.headline)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 8)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
                .tint(accent)
                .accessibilityIdentifier("install-test-button")
                .accessibilityHint("Меняет статус и увеличивает счётчик нажатий")

                Text("Natro Test · 1.0 (1)")
                    .font(.footnote)
                    .foregroundColor(.secondary)
                    .frame(maxWidth: .infinity)
                    .padding(.top, 8)
            }
            .padding(24)
            .padding(.top, 20)
            .frame(maxWidth: 520)
            .frame(maxWidth: .infinity)
        }
        .background(Color(uiColor: .systemGroupedBackground).ignoresSafeArea())
    }
}
