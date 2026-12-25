package com.aed.common.core.workflow.approvalworkflow;

/**
 * 审批流程 processKey 业务约定：processKey 决定业务类型，businessKey 承载业务主键 id。
 * 设计流程模型时必须使用这里的常量值，消费方按这些值分发到各自业务落库逻辑。
 * 语义：试验项发布接口已直接置为已发布，{@code test_item_release} 办结后只更新审批状态；
 * 其余发布/撤回流程仍在 agree 且办结后执行对应落库。reject 不改发布状态。
 */
public final class ApprovalProcessKeys {

    /** 试验项发布审批 */
    public static final String TEST_ITEM_RELEASE = "test_item_release";

    /** 试验项撤回审批 */
    public static final String TEST_ITEM_RECALL = "test_item_recall";

    /** 功能项发布审批 */
    public static final String FUN_TEST_ITEM_RELEASE = "fun_test_item_release";

    /** 功能项撤回审批 */
    public static final String FUN_TEST_ITEM_RECALL = "fun_test_item_recall";

    /** 功能点发布审批 */
    public static final String FUN_TEST_POINT_RELEASE = "fun_test_point_release";

    /** 功能点撤回审批 */
    public static final String FUN_TEST_POINT_RECALL = "fun_test_point_recall";

    private ApprovalProcessKeys() {
    }
}
