import Foundation

/// 触发 Best 表重新计算的输入快照。
///
/// 九个取值原本各自挂一个 `onChange(of:)`，整条修饰符链会超出类型检查器的表达式预算；
/// 合成一个快照后 `body` 只剩一次 `onChange`，也便于按字段 diff 出各自的副作用。
struct BestTableCalculationInputs: Equatable {
    let songsCount: Int
    let profileID: UUID?
    let server: String?
    let b35Count: Int
    let b15Count: Int
    let version: String?
    let constantMode: Best50ConstantMode
    let filters: BestTableFilterSettings
    let theoretical: Bool
}
