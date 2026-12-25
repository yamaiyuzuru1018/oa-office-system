# OA在线办公系统

Spring Boot 3 + Vue 3 + MySQL 办公系统，包含设备申请审批、签到、请假和报销审批、薪资、合同、工作汇报及知识库。

准备 JDK 17、Maven、MySQL 8，默认连接 localhost:3306 的 oa_office 数据库（root/123456）。可设置 DB_URL、DB_USER、DB_PASSWORD。执行 `mvn spring-boot:run` 后访问 http://localhost:8105 。Vue 3 使用 CDN。

详见 [设计文档](设计文档.md) 与 [操作说明](操作说明.md)。
