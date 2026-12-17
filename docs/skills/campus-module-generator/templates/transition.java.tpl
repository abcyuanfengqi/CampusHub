/**
 * 状态机集中流转方法模板（{{Entity}}）。
 * 所有状态变更必须走本方法，禁止在其他方法里直接 setStatus。
 * 复制到 {{Entity}}ServiceImpl 后替换 {{Entity}} 与允许的状态集合。
 */
private void transition({{Entity}} entity, String target) {
    String current = entity.getStatus();
    if (current == null || !ALLOWED_TRANSITIONS.getOrDefault(current, List.of()).contains(target)) {
        throw new BusinessException(ErrorCode.ILLEGAL_STATE,
                "非法状态流转: " + current + " -> " + target);
    }
    entity.setStatus(target);
}

// 允许的流转关系（与逻辑视图 L6 状态机图保持一致）
private static final Map<String, List<String>> ALLOWED_TRANSITIONS = Map.of(
        "DRAFT", List.of("PUBLISHED", "CANCELLED"),
        "PUBLISHED", List.of("IN_PROGRESS", "CANCELLED"),
        "IN_PROGRESS", List.of("FINISHED"),
        "FINISHED", List.of(),
        "CANCELLED", List.of()
);
