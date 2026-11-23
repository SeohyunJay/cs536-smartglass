import base64
import http.client
import json
import threading
import unittest
from unittest.mock import patch
import server


RESULT = {"status": "uncertain", "observed_state": "Crease not visible.",
          "feedback": "Cannot verify this view.", "suggested_action": "Tilt the open sheet toward the light.",
          "step_completed": False, "all_criteria_visible": False}


class ContractTests(unittest.TestCase):
    def setUp(self):
        self.tasks = server.load_tasks()
        self.body = {"request_id": "test-1", "task_id": "paper_airplane_v1", "step_id": "center_crease",
                     "step_number": 1, "image_base64": base64.b64encode(b"\xff\xd8test\xff\xd9").decode()}

    def response(self, result=RESULT):
        return {"status": "completed", "output": [{"type": "message", "content": [{"type": "output_text", "text": json.dumps(result)}]}]}

    def test_task_and_payload(self):
        request_id, task, step, image = server.validate_request(self.body, self.tasks)
        self.assertEqual(5, len(task["steps"]))
        payload = server.build_payload("gpt-4.1-mini", task, step, image)
        self.assertEqual("input_image", payload["input"][0]["content"][1]["type"])
        self.assertEqual("data:image/jpeg;base64," + self.body["image_base64"], payload["input"][0]["content"][1]["image_url"])
        self.assertTrue(payload["text"]["format"]["strict"])
        self.assertFalse(payload["store"])
        self.assertIn("center crease", payload["input"][0]["content"][0]["text"])

    def test_reject_bad_requests(self):
        for changes in ({"step_number": True}, {"step_number": 6}, {"step_id": "wings"}, {"task_id": "unknown"},
                        {"image_base64": "bad"}, {"image_base64": "A" * (server.MAX_JPEG * 2)}, {"request_id": "../x"}):
            with self.subTest(changes=list(changes)), self.assertRaises(server.RequestError):
                server.validate_request({**self.body, **changes}, self.tasks)

    def test_all_statuses(self):
        for status in server.STATUSES:
            self.assertEqual(status, server.parse_response(self.response({**RESULT, "status": status,
                             "step_completed":status=="completed", "all_criteria_visible":status=="completed"}))["status"])

    def test_refusal_incomplete_malformed(self):
        bad = [{"status": "incomplete"}, {"status": "completed", "output": [{"content": [{"type": "refusal"}]}]},
               self.response({**RESULT, "status": "maybe"}), self.response({**RESULT, "confidence": 1}),
               self.response({**RESULT, "feedback": 100}), self.response({**RESULT, "observed_state": ""})]
        bad += [self.response({**RESULT,"status":"completed"}),
                self.response({**RESULT,"status":"completed","step_completed":True}),
                self.response({**RESULT,"step_completed":1}),
                {"status":"completed","output":[{"content":[None]}]},
                {"status":"completed","output":{}}]
        for response in bad:
            with self.subTest(response=response), self.assertRaises(server.ProviderError):
                server.parse_response(response)

    def test_provider_sends_real_contract(self):
        class Response:
            def __enter__(self): return self
            def __exit__(self, *args): pass
            def read(self, limit): return json.dumps(ContractTests.response(ContractTests())).encode()
        _, task, step, image = server.validate_request(self.body, self.tasks)
        with patch("urllib.request.urlopen", return_value=Response()) as call:
            result = server.OpenAIProvider("fake-test-key", "gpt-4.1-mini")(task, step, image)
            self.assertEqual("uncertain", result["status"])
            request = call.call_args.args[0]
            self.assertEqual("https://api.openai.com/v1/responses", request.full_url)
            self.assertIn(image, request.data.decode())
            self.assertEqual(30, call.call_args.kwargs["timeout"])

    def test_missing_key(self):
        with self.assertRaises(server.ProviderError): server.OpenAIProvider("", "gpt-4.1-mini")({}, {}, "")

    def test_provider_http_error_preserves_status_without_body(self):
        import io
        import urllib.error
        _, task, step, image = server.validate_request(self.body, self.tasks)
        failure = urllib.error.HTTPError("https://api.openai.com/v1/responses", 429,
                                        "Rejected", {}, io.BytesIO(b"sensitive-provider-body"))
        with patch("urllib.request.urlopen", side_effect=failure):
            with self.assertRaises(server.ProviderError) as raised:
                server.OpenAIProvider("fake-key", "gpt-4.1-mini")(task, step, image)
        self.assertIn("OpenAI HTTP 429", str(raised.exception))
        self.assertNotIn("sensitive-provider-body", str(raised.exception))
        self.assertNotIn("fake-key", str(raised.exception))


class HttpTests(unittest.TestCase):
    def setUp(self):
        ContractTests.setUp(self)
        self.seen = []
        def provider(task, step, image):
            self.seen.append((task, step, image)); return RESULT
        self.http = server.AssistantServer(("127.0.0.1", 0), "test-token-abcdefghijklmnopqrstuvwxyz", provider)
        self.thread = threading.Thread(target=self.http.serve_forever, daemon=True); self.thread.start()

    def tearDown(self):
        self.http.shutdown(); self.http.server_close(); self.thread.join()

    def post(self, token="test-token-abcdefghijklmnopqrstuvwxyz", body=None, origin=None, path="/analyze"):
        connection = http.client.HTTPConnection("127.0.0.1", self.http.server_port, timeout=5)
        headers = {"Authorization": "Bearer " + token, "Content-Type": "application/json"}
        if origin: headers["Origin"] = origin
        connection.request("POST", path, json.dumps(self.body if body is None else body), headers)
        response = connection.getresponse(); code = response.status; payload = json.loads(response.read())
        connection.close(); return code, payload

    def test_local_end_to_end(self):
        code, data = self.post()
        self.assertEqual(200, code); self.assertEqual(self.body["request_id"], data["request_id"])
        self.assertEqual("uncertain", data["result"]["status"])
        self.assertEqual(self.body["image_base64"], self.seen[0][2])

    def test_auth_origin_and_malformed(self):
        self.assertEqual(401, self.post(token="wrong")[0])
        self.assertEqual(403, self.post(origin="https://untrusted.example")[0])
        self.assertEqual(400, self.post(body={})[0]); self.assertEqual([], self.seen)

    def test_busy_and_provider_failure(self):
        self.http.gate.acquire()
        try: self.assertEqual(429, self.post()[0])
        finally: self.http.gate.release()
        def fail(*args): raise server.ProviderError("test failure")
        self.http.provider = fail
        self.assertEqual(502, self.post()[0])
        self.http.provider = lambda *args: RESULT
        self.assertEqual(200, self.post()[0])

    def test_question_endpoint_and_bad_context(self):
        class Tutor:
            def ask(self,task,step,question,recent): return {"answer":"Keep the folded layers outside."}
        self.http.provider=Tutor()
        body={**self.body,"question":"Explain the fold", "recent_observations":["uncertain crease"]}
        del body["image_base64"]
        code,result=self.post(body=body,path="/ask")
        self.assertEqual(200,code);self.assertIn("answer",result["result"])
        self.assertEqual(400,self.post(body={**body,"question":"x"*501},path="/ask")[0])
        self.assertEqual(400,self.post(body={**body,"recent_observations":[None]},path="/ask")[0])
        self.assertEqual(400,self.post(body=[],path="/ask")[0])

    def test_tutor_payload_contains_no_image_and_cannot_change_state(self):
        provider=server.OpenAIProvider("fake-key","gpt-4.1-mini")
        task=self.tasks["paper_airplane_v1"]
        response={"status":"completed","output":[{"content":[{"type":"output_text","text":'{"answer":"Try a side view."}'}]}]}
        with patch.object(provider,"request",return_value=response) as request:
            self.assertEqual("Try a side view.",provider.ask(task,task["steps"][0],"Why?",[])["answer"])
            payload=request.call_args.args[0]
            self.assertNotIn("input_image",json.dumps(payload))
            self.assertIn("NO current image",payload["instructions"])


if __name__ == "__main__": unittest.main()
