package edu.minispring.venue.scan;

import edu.minispring.core.MiniApplicationContext;
import edu.minispring.core.ScopeType;
import edu.minispring.venue.CampusNoticeSender;
import edu.minispring.venue.EmailNoticeSender;
import edu.minispring.venue.VenueOperations;
import edu.minispring.venue.VenueStore;

public final class ScanDemo {
    public static void main(String[] args) {
        try (MiniApplicationContext context = new MiniApplicationContext()) {
            // 扫描现有场地业务中的 VenueStore 和 VenueService。
            context.scan("edu.minispring.venue");

            // 保留通知 Bean 的指定名称，满足 VenueService 的 @Qualifier("emailNotice")。
            context.register("campusNotice", CampusNoticeSender.class, ScopeType.SINGLETON);
            context.register("emailNotice", EmailNoticeSender.class, ScopeType.SINGLETON);
            context.start();

            // 首次获取时创建服务，注入仓储和邮件发送器，并进行 AOP 增强。
            VenueOperations service = context.getBean(VenueOperations.class);
            System.out.println(service.reserve("A-801", "教学楼 201", "小林"));
            System.out.println("登记数量: " + service.getRegisteredCount());

            // 扫描注册的服务和仓储默认采用单例作用域。
            System.out.println("同一个服务单例: " + (service == context.getBean("venueService")));
            System.out.println("仓储记录: " + context.getBean(VenueStore.class).findAll());
            System.out.println("邮件记录: " + context.getBean(EmailNoticeSender.class).getDeliveries());
            System.out.println(context.getBeanAccessStats());
        }
    }
}
