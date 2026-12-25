package demo;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication @RestController @RequestMapping("/api")
public class OaOfficeApplication {
 private final JdbcTemplate db;
 private final Map<String,List<String>> fields=Map.of(
 "employees",List.of("name","department","position"),
 "equipment",List.of("name","asset_no","available","location","notes"),
 "equipment_requests",List.of("employee_id","equipment_id","quantity","reason"),
 "attendance",List.of("employee_id","check_date","check_time","notes"),
 "leave_requests",List.of("employee_id","start_date","end_date","reason"),
 "reimbursements",List.of("employee_id","amount","expense_type","reason"),
 "salaries",List.of("employee_id","pay_month","base_pay","bonus","deduction"),
 "contracts",List.of("employee_id","contract_no","start_date","end_date","content","status"),
 "work_reports",List.of("employee_id","report_date","title","content"),
 "knowledge",List.of("category","title","content","author"));
 private final Set<String> approvals=Set.of("equipment_requests","leave_requests","reimbursements");
 public OaOfficeApplication(JdbcTemplate db){this.db=db;}
 public static void main(String[] args){SpringApplication.run(OaOfficeApplication.class,args);}
 private ResponseStatusException bad(String s){return new ResponseStatusException(HttpStatus.BAD_REQUEST,s);}
 private void check(String m){if(!fields.containsKey(m))throw new ResponseStatusException(HttpStatus.NOT_FOUND,"未知模块");}
 private Map<String,Object> clean(String m,Map<String,Object>b){Map<String,Object>d=new LinkedHashMap<>();for(String f:fields.get(m)){if(!b.containsKey(f))throw bad("缺少字段 "+f);d.put(f,b.get(f));}
  if(m.equals("salaries")){BigDecimal net=number(d.get("base_pay")).add(number(d.get("bonus"))).subtract(number(d.get("deduction")));if(net.signum()<0)throw bad("实发薪资不能为负");d.put("net_pay",net);}
  if(m.equals("equipment_requests")&&number(d.get("quantity")).signum()<=0)throw bad("申请数量必须大于零");
  if(m.equals("leave_requests")&&d.get("end_date").toString().compareTo(d.get("start_date").toString())<0)throw bad("结束日期不能早于开始日期");
  if(m.equals("reimbursements")&&number(d.get("amount")).signum()<=0)throw bad("报销金额必须大于零");
  return d;}
 private BigDecimal number(Object x){return new BigDecimal(String.valueOf(x));}
 @GetMapping("/{module}")public List<Map<String,Object>> list(@PathVariable String module){check(module);return db.queryForList("SELECT * FROM "+module+" ORDER BY id DESC");}
 @PostMapping("/{module}")public Map<String,Object> create(@PathVariable String module,@RequestBody Map<String,Object>b){check(module);Map<String,Object>d=clean(module,b);if(approvals.contains(module)){d.put("status","待审核");d.put("review_note","");}long id=new SimpleJdbcInsert(db).withTableName(module).usingGeneratedKeyColumns("id").executeAndReturnKey(d).longValue();return Map.of("id",id);}
 private void editable(String m,long id){if(approvals.contains(m)){String s=db.queryForObject("SELECT status FROM "+m+" WHERE id=?",String.class,id);if(!"待审核".equals(s))throw bad("已审核记录不可直接修改或删除");}}
 @PutMapping("/{module}/{id}")public Map<String,Object> update(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,Object>b){check(module);editable(module,id);Map<String,Object>d=clean(module,b);String set=String.join(",",d.keySet().stream().map(k->k+"=?").toList());Object[]a=Arrays.copyOf(d.values().toArray(),d.size()+1);a[d.size()]=id;db.update("UPDATE "+module+" SET "+set+" WHERE id=?",a);return Map.of("ok",true);}
 @DeleteMapping("/{module}/{id}")public Map<String,Object> delete(@PathVariable String module,@PathVariable long id){check(module);editable(module,id);db.update("DELETE FROM "+module+" WHERE id=?",id);return Map.of("ok",true);}
 @PostMapping("/{module}/{id}/review")@Transactional public Map<String,Object> review(@PathVariable String module,@PathVariable long id,@RequestBody Map<String,String>b){if(!approvals.contains(module))throw bad("该模块不支持审批");String status=b.get("status");if(!Set.of("已通过","已驳回").contains(status))throw bad("审批状态无效");int n=db.update("UPDATE "+module+" SET status=?,review_note=? WHERE id=? AND status='待审核'",status,b.getOrDefault("note",""),id);if(n!=1)throw bad("记录不存在或已审核");
  if(module.equals("equipment_requests")&&status.equals("已通过")){Map<String,Object>r=db.queryForMap("SELECT equipment_id,quantity FROM equipment_requests WHERE id=?",id);int q=((Number)r.get("quantity")).intValue();if(db.update("UPDATE equipment SET available=available-? WHERE id=? AND available>=?",q,r.get("equipment_id"),q)!=1)throw bad("设备可用数量不足");}
  return Map.of("ok",true);}
 @PostMapping("/attendance/checkin")public Map<String,Object> checkin(@RequestBody Map<String,Object>b){long id=Long.parseLong(String.valueOf(b.get("employee_id")));LocalDateTime now=LocalDateTime.now();db.update("INSERT INTO attendance(employee_id,check_date,check_time,notes) VALUES(?,?,?,?)",id,now.toLocalDate(),now.toLocalTime().withNano(0),Objects.toString(b.get("notes"),""));return Map.of("ok",true);}
 @GetMapping("/stats")public Map<String,Object> stats(){Map<String,Object>r=new LinkedHashMap<>();for(String t:fields.keySet())r.put(t,db.queryForObject("SELECT COUNT(*) FROM "+t,Integer.class));int pending=0;for(String t:approvals)pending+=db.queryForObject("SELECT COUNT(*) FROM "+t+" WHERE status='待审核'",Integer.class);r.put("pending",pending);return r;}
}
