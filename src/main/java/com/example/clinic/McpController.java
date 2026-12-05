package com.example.clinic;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.security.Principal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController class McpController {
 private final ClinicService service; private final ObjectMapper mapper;
 McpController(ClinicService service,ObjectMapper mapper){this.service=service;this.mapper=mapper;}
 private Map<String,Object> schema(Map<String,Object> props,List<String> required){return Map.of("type","object","properties",props,"required",required,"additionalProperties",false);}
 private Map<String,Object> def(String name,String desc,Map<String,Object> schema){return Map.of("name",name,"description",desc,"inputSchema",schema);}
 private List<Map<String,Object>> tools(){return List.of(
  def("available_slots","List unbooked clinic slots",schema(Map.of(),List.of())),
  def("my_appointments","List only the authenticated patient's requests and appointments",schema(Map.of(),List.of())),
  def("clinic_faq","Answer a limited non-clinical FAQ",schema(Map.of("topic",Map.of("type","string","enum",List.of("hours","contact","emergency"))),List.of("topic"))),
  def("request_appointment","Submit a booking request for staff confirmation; does not book",schema(Map.of("slot_id",Map.of("type","integer","minimum",1)),List.of("slot_id"))));}
 @PostMapping(value="/mcp", consumes=MediaType.APPLICATION_JSON_VALUE, produces=MediaType.APPLICATION_JSON_VALUE)
 ResponseEntity<?> rpc(@RequestBody Map<String,Object> body,Principal principal){
  Object id=body.get("id"); String method=String.valueOf(body.get("method"));
  if(!"2.0".equals(body.get("jsonrpc"))) return ResponseEntity.badRequest().body(Map.of("jsonrpc","2.0","id",id==null?"":id,"error",Map.of("code",-32600,"message","Invalid Request")));
  if(id==null && method.startsWith("notifications/")) return ResponseEntity.accepted().build();
  Object result;
  try {
   switch(method){
    case "initialize" -> result=Map.of("protocolVersion","2025-11-25","capabilities",Map.of("tools",Map.of("listChanged",false)),"serverInfo",Map.of("name","clinic-demo","version","0.1.0"));
    case "ping" -> result=Map.of();
    case "tools/list" -> result=Map.of("tools",tools());
    case "tools/call" -> {
     if(!(body.get("params") instanceof Map<?,?> params) || !(params.get("name") instanceof String name)) throw new IllegalArgumentException("Missing tool name");
     Map<String,Object> args=new HashMap<>();
     if(params.get("arguments") instanceof Map<?,?> raw) raw.forEach((k,v)->args.put(String.valueOf(k),v));
     String auditName=Set.of("available_slots","my_appointments","clinic_faq","request_appointment").contains(name)?name:"unknown_tool";
     service.attempt(principal.getName(),auditName);
     try { result=Map.of("content",List.of(Map.of("type","text","text",mapper.writeValueAsString(service.tool(principal.getName(),name,args))))); }
     catch(IllegalArgumentException e){ service.failed(principal.getName(),auditName); result=Map.of("isError",true,"content",List.of(Map.of("type","text","text",e.getMessage()))); }
    }
    default -> {return ResponseEntity.ok(Map.of("jsonrpc","2.0","id",id==null?"":id,"error",Map.of("code",-32601,"message","Method not found")));}
   }
   return ResponseEntity.ok(Map.of("jsonrpc","2.0","id",id==null?"":id,"result",result));
  } catch(Exception e){return ResponseEntity.status(500).body(Map.of("jsonrpc","2.0","id",id==null?"":id,"error",Map.of("code",-32603,"message","Internal error")));}
 }
}
