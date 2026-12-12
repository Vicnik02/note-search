# Spring 事务笔记

## 事务的四个特性 ACID

原子性（Atomicity）：事务里的所有操作要么全部成功，要么全部回滚。
一致性（Consistency）：事务前后数据库从一个一致状态转移到另一个一致状态。
隔离性（Isolation）：并发事务之间互不干扰。
持久性（Durability）：事务提交后即使系统崩溃数据也不会丢失。

## 隔离级别

读未提交（READ UNCOMMITTED）：可能读到别的事务还没提交的数据，会出现脏读。
读已提交（READ COMMITTED）：只能读到已提交的数据，避免脏读。
可重复读（REPEATABLE READ）：同一事务里多次读同一行结果一致，MySQL InnoDB 默认级别。
串行化（SERIALIZABLE）：最严格，事务串行执行，性能最差。

## Spring 中的事务传播行为

REQUIRED 是默认值：当前有事务就加入，没有就新建一个。
REQUIRES_NEW 总是新建事务，原事务挂起。
NESTED 在当前事务内嵌套一个 savepoint，子事务回滚不影响父事务。

## 常见坑

同一个类里方法 A 调用方法 B，B 上的 @Transactional 不生效——因为 Spring AOP 代理只拦截外部调用。
事务方法里 catch 了异常但没抛出，事务不会回滚。
