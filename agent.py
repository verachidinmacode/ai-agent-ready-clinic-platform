"""Deterministic LangGraph client. It never executes staff decisions."""
import argparse
import getpass
import json
from typing import TypedDict
import requests
from langgraph.graph import StateGraph, START, END

class State(TypedDict, total=False):
    tool: str
    arguments: dict
    username: str
    password: str
    result: dict

def invoke_tool(state: State):
    response = requests.post('http://127.0.0.1:8080/mcp', auth=(state['username'], state['password']),
        headers={'Accept':'application/json, text/event-stream'},
        json={'jsonrpc':'2.0','id':1,'method':'tools/call','params':{'name':state['tool'],'arguments':state['arguments']}}, timeout=10)
    response.raise_for_status()
    return {'result': response.json()}

builder = StateGraph(State)
builder.add_node('clinic_tool', invoke_tool)
builder.add_edge(START, 'clinic_tool')
builder.add_edge('clinic_tool', END)
graph = builder.compile()

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description='Run one patient-scoped clinic action')
    parser.add_argument('tool', choices=['available_slots','my_appointments','clinic_faq','request_appointment'])
    parser.add_argument('--topic', choices=['hours','contact','emergency'])
    parser.add_argument('--slot-id', type=int)
    parser.add_argument('--user', default='alice')
    args=parser.parse_args()
    if args.tool == 'clinic_faq' and not args.topic: parser.error('clinic_faq requires --topic')
    if args.tool == 'request_appointment' and not args.slot_id: parser.error('request_appointment requires --slot-id')
    arguments = {'topic':args.topic} if args.tool == 'clinic_faq' else {'slot_id':args.slot_id} if args.tool == 'request_appointment' else {}
    state=graph.invoke({'tool':args.tool,'arguments':arguments,'username':args.user,'password':getpass.getpass('Patient password: ')})
    print(json.dumps(state['result'], indent=2))
