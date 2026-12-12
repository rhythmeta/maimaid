/// A populated rank or DX-star segment in the exported Best 50 selection.
struct Best50ExportBucket: Equatable, Sendable {
    /// A rank (such as "SSS+") or a DX star count ("0" through "6").
    let key: String
    let count: Int
    let proportion: Double
}
