package com.example.clinic;
import java.security.Principal;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/staff") class StaffController {
 private final ClinicService service; StaffController(ClinicService s){service=s;}
 @GetMapping("/requests") Object queue(Principal p){return service.pending(p.getName());}
 @PostMapping("/requests/{id}/{decision}") ResponseEntity<?> decide(Principal p,@PathVariable UUID id,@PathVariable String decision){
  if(!decision.equals("approve") && !decision.equals("reject")) return ResponseEntity.badRequest().body(Map.of("error","Use approve or reject"));
  try{return ResponseEntity.ok(service.decide(p.getName(),id,decision.equals("approve")));}
  catch(IllegalArgumentException e){service.failed(p.getName(),"decision");return ResponseEntity.status(409).body(Map.of("error",e.getMessage()));}
 }
}
