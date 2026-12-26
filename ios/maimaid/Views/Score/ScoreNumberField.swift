import SwiftUI
import UIKit

/// Validate the complete proposed edit before UIKit displays it, including paste and selection replacement.
struct ScoreNumberField: UIViewRepresentable {
    @Binding var text: String
    @Binding var focused: Bool
    let placeholder: String
    let fontSize: CGFloat
    var decimal = false
    var compact = false
    let acceptedText: (String) -> String?

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> UITextField {
        let field = UITextField()
        field.delegate = context.coordinator
        field.keyboardType = decimal ? .decimalPad : .numberPad
        field.returnKeyType = decimal ? .next : .done
        field.textAlignment = compact ? .natural : .center
        field.adjustsFontSizeToFitWidth = true
        field.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        field.addTarget(context.coordinator, action: #selector(Coordinator.changed), for: .editingChanged)
        return field
    }

    func updateUIView(_ field: UITextField, context: Context) {
        context.coordinator.parent = self
        let font = UIFont.monospacedDigitSystemFont(ofSize: fontSize, weight: compact ? .bold : .black)
        field.font = font.fontDescriptor.withDesign(.rounded).map { UIFont(descriptor: $0, size: fontSize) } ?? font
        field.minimumFontSize = fontSize * 0.5
        field.placeholder = placeholder
        if field.text != text { field.text = text }
        if focused && !field.isFirstResponder { field.becomeFirstResponder() }
        if !focused && field.isFirstResponder { field.resignFirstResponder() }
    }

    @MainActor final class Coordinator: NSObject, UITextFieldDelegate {
        var parent: ScoreNumberField
        init(_ parent: ScoreNumberField) { self.parent = parent }

        func textFieldDidBeginEditing(_ field: UITextField) {
            if !parent.focused { parent.focused = true }
        }

        func textFieldDidEndEditing(_ field: UITextField) {
            if parent.focused { parent.focused = false }
        }

        func textField(_ field: UITextField, shouldChangeCharactersInRanges ranges: [NSValue],
                       replacementString string: String) -> Bool {
            let current = field.text ?? ""
            guard ranges.count == 1, let range = ranges.first?.rangeValue,
                  let selection = Range(range, in: current) else { return false }
            let proposed = current.replacingCharacters(in: selection, with: string)
            guard let accepted = parent.acceptedText(proposed) else { return false }
            if proposed == accepted { return true }

            // Normalized decimal separators and grouped scores need an explicit caret position.
            field.text = accepted
            parent.text = accepted
            let offset = max(0, accepted.utf16.count - (current.utf16.count - NSMaxRange(range)))
            if let caret = field.position(from: field.beginningOfDocument, offset: offset) {
                field.selectedTextRange = field.textRange(from: caret, to: caret)
            }
            return false
        }

        @objc func changed(_ field: UITextField) {
            guard let value = parent.acceptedText(field.text ?? "") else {
                field.text = parent.text
                return
            }
            if field.text != value { field.text = value }
            parent.text = value
        }
    }
}
