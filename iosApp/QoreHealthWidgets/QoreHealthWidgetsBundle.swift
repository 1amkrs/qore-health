import SwiftUI
import WidgetKit

@main
struct QoreHealthWidgetsBundle: WidgetBundle {
    var body: some Widget {
        QoreTodayWidget()
        QoreWorkoutLiveActivity()
    }
}
