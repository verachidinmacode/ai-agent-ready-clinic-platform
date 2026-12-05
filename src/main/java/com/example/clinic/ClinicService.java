package com.example.clinic;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service class ClinicService {
 private final JdbcTemplate db;
 ClinicService(JdbcTemplate db) { this.db=db; }
 private void audit(String actor,String action,String outcome,UUID id) {
  db.update("INSERT INTO audit_events(actor,action,outcome,request_id) VALUES (?,?,?,?)",actor,action,outcome,id);
 }
 @Transactional(propagation=org.springframework.transaction.annotation.Propagation.REQUIRES_NEW) public void attempt(String actor,String action) { audit(actor,action,"ATTEMPT",null); }
 @Transactional public Object tool(String actor,String name,Map<String,Object> args) {
  Object result;
  switch(name) {
   case "available_slots" -> result=db.queryForList("SELECT id, starts_at, clinician FROM slots WHERE booked=false AND starts_at > now() ORDER BY starts_at");
   case "my_appointments" -> result=db.queryForList("SELECT r.id,r.status,r.created_at,s.starts_at,s.clinician FROM appointment_requests r JOIN slots s ON s.id=r.slot_id WHERE r.patient_id=? ORDER BY r.created_at DESC",actor);
   case "clinic_faq" -> {
    String topic=String.valueOf(args.getOrDefault("topic",""));
    result=switch(topic) {
     case "hours" -> "Demo clinic hours: Monday to Friday, 9 a.m. to 5 p.m. local time.";
     case "contact" -> "Contact the clinic directly using its published phone number. This demo does not contain real contact information.";
     case "emergency" -> "For an emergency, contact local emergency services immediately.";
     default -> "I can answer demo questions about hours, contact, or emergencies. For medical advice, contact a clinician.";
    };
   }
   case "request_appointment" -> {
    Object raw=args.get("slot_id");
    if (!(raw instanceof Number) || ((Number)raw).longValue()<=0 || ((Number)raw).doubleValue()!=((Number)raw).longValue()) throw new IllegalArgumentException("slot_id must be a positive integer");
    long slot=((Number)raw).longValue();
    var available=db.queryForList("SELECT id FROM slots WHERE id=? AND booked=false AND starts_at > now()",slot);
    if(available.isEmpty()) throw new IllegalArgumentException("Slot unavailable");
    UUID id=UUID.randomUUID();
    db.update("INSERT INTO appointment_requests(id,patient_id,slot_id,status) VALUES (?,?,?,'PENDING')",id,actor,slot);
    result=Map.of("request_id",id.toString(),"status","PENDING","message","Awaiting staff confirmation; this is not a booked appointment.");
    audit(actor,name,"SUCCESS",id); return result;
   }
   default -> throw new IllegalArgumentException("Unknown tool");
  }
  audit(actor,name,"SUCCESS",null); return result;
 }
 @Transactional public List<Map<String,Object>> pending(String staff) {
  var rows=db.queryForList("SELECT r.id,r.patient_id,r.created_at,s.starts_at,s.clinician FROM appointment_requests r JOIN slots s ON s.id=r.slot_id WHERE r.status='PENDING' ORDER BY r.created_at");
  audit(staff,"review_queue","SUCCESS",null); return rows;
 }
 @Transactional public Map<String,Object> decide(String staff,UUID id,boolean approve) {
  var rows=db.queryForList("SELECT slot_id,status FROM appointment_requests WHERE id=? FOR UPDATE",id);
  if(rows.isEmpty() || !"PENDING".equals(rows.get(0).get("status"))) throw new IllegalArgumentException("Request not found or already decided");
  long slot=((Number)rows.get(0).get("slot_id")).longValue();
  String status="REJECTED";
  if(approve) {
   int changed=db.update("UPDATE slots SET booked=true WHERE id=? AND booked=false AND starts_at > now()",slot);
   status=changed==1?"APPROVED":"UNAVAILABLE";
  }
  db.update("UPDATE appointment_requests SET status=?,decided_at=now(),decided_by=? WHERE id=?",status,staff,id);
  audit(staff,approve?"approve_request":"reject_request",status,id);
  return Map.of("request_id",id.toString(),"status",status);
 }
 @Transactional public void failed(String actor,String action) { audit(actor,action,"FAILED",null); }
}
