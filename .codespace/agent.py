#!/usr/bin/env python3
"""Agent lane runner inside Codespace. Reads key from env secret, never prints it.
Usage: agent.py <lane> <task-file>
Lanes: nim1..nim3 (NVIDIA_NIM_API_KEY_n), th1..th2 (TOKENHARBOR_API_KEY_n)
Calls OpenAI-compatible chat, writes model reply to .codespace/agent-output-<lane>.md
"""
import json,os,sys,urllib.request
LANES={
 "nim1":("NVIDIA_NIM_API_KEY_1","https://integrate.api.nvidia.com/v1","nvidia/nemotron-3-super-120b-a12b"),
 "nim2":("NVIDIA_NIM_API_KEY_2","https://integrate.api.nvidia.com/v1","qwen/qwen3-coder-480b-a35b-instruct"),
 "nim3":("NVIDIA_NIM_API_KEY_3","https://integrate.api.nvidia.com/v1","nvidia/nemotron-3-super-120b-a12b"),
 "th1":("TOKENHARBOR_API_KEY_1","https://tokenharbor.ai/v1","deepseek-v4"),
 "th2":("TOKENHARBOR_API_KEY_2","https://tokenharbor.ai/v1","mimo-v2"),
}
def main():
    lane=sys.argv[1]; task=open(sys.argv[2]).read()
    env,base,model=LANES[lane]
    key=os.environ.get(env)
    if not key:
        print(f"MISSING_SECRET {env}"); return 2
    body=json.dumps({"model":model,"messages":[{"role":"system","content":"You are a coding agent in a GitHub Codespace. Output code changes only."},{"role":"user","content":task}],"temperature":0.2}).encode()
    req=urllib.request.Request(base+"/chat/completions",data=body,method="POST")
    req.add_header("Authorization","Bearer "+key); req.add_header("Content-Type","application/json")
    with urllib.request.urlopen(req,timeout=300) as r:
        data=json.loads(r.read())
    out=data["choices"][0]["message"]["content"]
    path=f".codespace/agent-output-{lane}.md"
    open(path,"w").write(out)
    print(f"OK {lane} model={model} chars={len(out)} -> {path}")
    return 0
if __name__=="__main__":
    raise SystemExit(main())
