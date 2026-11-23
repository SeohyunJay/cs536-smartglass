"""Explicitly send a chosen JPEG to the running proxy for real AI testing.
No pictures are bundled and no images are stored by this tool. Requires a proxy.
"""
import argparse
import base64
import json
import os
from pathlib import Path
import urllib.request
import uuid

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("image", type=Path)
parser.add_argument("--step", type=int, choices=range(1,6), required=True)
args = parser.parse_args()
token = os.environ.get("ASSISTANT_PROXY_TOKEN", "")
if len(token)<24: parser.error("Set ASSISTANT_PROXY_TOKEN to the running proxy's local token (not the cloud API key).")
image = args.image.read_bytes()
if not 4<=len(image)<=2*1024*1024 or not image.startswith(b"\xff\xd8"): parser.error("Use a JPEG up to 2 MB.")
task = json.loads((Path(__file__).resolve().parents[1]/"android/app/src/main/assets/tasks/paper_airplane.json").read_text(encoding="utf-8"))
body = {"request_id":str(uuid.uuid4()),"task_id":task["id"],"step_id":task["steps"][args.step-1]["id"],
        "step_number":args.step,"image_base64":base64.b64encode(image).decode(),"recent_observations":[]}
request = urllib.request.Request("http://127.0.0.1:8765/analyze",data=json.dumps(body).encode(),
                                 headers={"Authorization":"Bearer "+token,"Content-Type":"application/json"})
with urllib.request.urlopen(request,timeout=45) as response:
    print(json.dumps(json.load(response),indent=2))
