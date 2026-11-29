enum B50ExportFilterTone: Hashable {
    case primary, secondary
    case basic, advanced, expert
    // maimai's official chart difficulty names.
    // swiftlint:disable:next inclusive_language
    case master, remaster
    // The game's All Perfect badge code.
    // swiftlint:disable:next identifier_name
    case ap
    case fc, fdx, fs
}
