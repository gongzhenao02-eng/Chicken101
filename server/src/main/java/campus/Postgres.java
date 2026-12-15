package campus;

import java.util.*;
import java.util.regex.Pattern;
import java.sql.*;
import java.lang.reflect.*;
import java.time.OffsetDateTime;
import javax.sql.DataSource;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.datasource.*;
import org.springframework.core.env.Environment;

/** Only repository JDBC calls use the adapter. Flyway and the transaction manager use the original pool. */
@Configuration(proxyBeanMethods=false)
@Profile("postgres")
class Postgres {
    private static final Pattern MERGE=Pattern.compile(
        "(?is)^\\s*merge\\s+into\\s+(\\w+)\\s*(?:\\(([^)]+)\\))?\\s*key\\s*\\(([^)]+)\\)\\s*(values.*)$");
    private static final Map<String,String> IMPLICIT=Map.of(
        "blocked","account_id,other_id","personal_alarm","account_id,target,rev,lead_min,fire_at,seen,acknowledged",
        "notice_read","account_id,object_id,version","binding","target,room_id,entry_id",
        "read_cursor","account_id,room_id,last_id","message_read","account_id,entry_id",
        "subscription","account_id,target,muted","resource_feedback","target,account_id,reason,updated_at,resource_version",
        "event_art","event_id,caption,license_note,media_type,content","enrolment","event_id,account_id,state,ticket,confirmed_revision");

    static String sql(String query){
        String q=query.replace("next value for queue_order","nextval('queue_order')")
            .replace("dateadd(minute,-lead_min,cast(? as timestamp with time zone))","(cast(? as timestamptz)-lead_min*interval '1 minute')")
            .replaceAll("dateadd\\((minute|hour|day),(-?[0-9]+),current_timestamp\\)","(current_timestamp+interval '$2 $1')");
        var m=MERGE.matcher(q);
        if(!m.matches())return q;
        var cols=Objects.requireNonNull(m.group(2)==null?IMPLICIT.get(m.group(1)):m.group(2)).replaceAll("\\s","");
        var keys=m.group(3).replaceAll("\\s","");
        var fields=new ArrayList<>(List.of(cols.split(",")));
        fields.removeAll(List.of(keys.split(",")));
        fields.replaceAll(f->f+"=excluded."+f);
        return "insert into "+m.group(1)+"("+cols+") "+m.group(4)+" on conflict ("+keys+") do "+
                (fields.isEmpty()?"nothing":"update set "+String.join(",",fields));
    }
    static Connection adapt(Connection delegate) {
        return (Connection)Proxy.newProxyInstance(Postgres.class.getClassLoader(),new Class[]{Connection.class},
            (proxy,method,args)->{
                if(method.getName().equals("prepareStatement"))args[0]=sql((String)args[0]);
                try{return method.invoke(delegate,args);}
                catch(InvocationTargetException ex){throw ex.getCause();}
            });
    }
    @Bean JdbcTemplate jdbcTemplate(DataSource pool,Environment env){
        if(env.getRequiredProperty("spring.datasource.password").isBlank()||
           env.getRequiredProperty("spring.datasource.username").isBlank()||
           !env.getRequiredProperty("spring.datasource.url").startsWith("jdbc:postgresql:"))
            throw new IllegalStateException("PostgreSQL credentials required");
        return template(pool);
    }
    static JdbcTemplate template(DataSource pool){
        var data=new DelegatingDataSource(new TransactionAwareDataSourceProxy(pool)){
            @Override public Connection getConnection() throws SQLException{return adapt(super.getConnection());}
        };
        return new JdbcTemplate(data){
            @Override protected RowMapper<Map<String,Object>> getColumnMapRowMapper(){
                return new ColumnMapRowMapper(){
                    @Override protected Object getColumnValue(ResultSet rs,int index) throws SQLException{
                        if(rs.getMetaData().getColumnTypeName(index).equalsIgnoreCase("timestamptz"))
                            return rs.getObject(index,OffsetDateTime.class);
                        return super.getColumnValue(rs,index);
                    }
                };
            }
        };
    }
}
