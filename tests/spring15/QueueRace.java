package campus;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;

public class QueueRace {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        var ds=new DriverManagerDataSource("jdbc:h2:mem:race;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=30000","demo","");
        var db=new JdbcTemplate(ds);
        var fly=Flyway.configure().dataSource(ds).load();fly.migrate();check(fly.migrate().migrationsExecuted==0);
        var store=new Store(db);var reg=new Registration(store,new Landmarks(store,new ObjectMapper()));
        var tx=new TransactionTemplate(new DataSourceTransactionManager(ds));
        for(int i=1;i<=50;i++)db.update("insert into account(username,nickname,password_hash) values(?,?,?)","fixture"+i,"fixture"+i,"fixture");
        db.update("insert into campus_event(creator_id,title,starts_at,place,gate,organizer,participation,mode_name,capacity,waitlist) values(1,'fixture',dateadd(day,2,current_timestamp),'Lake','Bridge','test','test','LIMITED',10,true)");
        var start=new CountDownLatch(1);var ready=new CountDownLatch(50);
        var futures=new ArrayList<Future<?>>();
        try(var pool=Executors.newFixedThreadPool(50)){
            for(int i=1;i<=50;i++){
                var auth=new UsernamePasswordAuthenticationToken("fixture"+i,null);
                var b=Map.<String,Object>of("action","join","revision",1,"clientId",UUID.randomUUID().toString());
                futures.add(pool.submit(()->{
                    ready.countDown();start.await();
                    tx.execute(t->reg.enrol(auth,1,b));
                    check(Boolean.TRUE.equals(tx.execute(t->reg.enrol(auth,1,b)).get("replayed")));return 0;
                }));
            }
            ready.await();start.countDown();for(var f:futures)f.get();
        }
        check(Registration.count(store,1,"IN")==10&&Registration.count(store,1,"WAIT")==40);
        System.out.println("PASS 50 concurrent transactional enrolments, 10 in, 40 waiting and 50 retries");
        var first=db.queryForList("select account_id from enrolment where state='WAIT' order by ticket limit 2",Long.class);
        for(long i:db.queryForList("select account_id from enrolment where state='IN' order by ticket limit 2",Long.class)){
            var auth=new UsernamePasswordAuthenticationToken("fixture"+i,null);
            tx.execute(t->reg.enrol(auth,1,Map.of("action","leave","revision",1,"clientId",UUID.randomUUID().toString())));
        }
        check(Registration.count(store,1,"IN")==10&&Registration.count(store,1,"WAIT")==38);
        for(long i:first)check(db.queryForObject("select state from enrolment where account_id=?",String.class,i).equals("IN"));
        check(db.queryForObject("select count(*) from alert",Integer.class)==2);
        System.out.println("PASS both oldest tickets promoted in order, two notifications, two withdrawals");
    }
}
