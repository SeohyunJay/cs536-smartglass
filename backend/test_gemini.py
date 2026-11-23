import io
import json
import unittest
import urllib.error
from unittest.mock import patch
import server
from test_server import RESULT


class GeminiTests(unittest.TestCase):
    def setUp(self):
        self.task = server.load_tasks()['paper_airplane_v1']
        self.provider = server.GeminiProvider('test-secret', 'gemini-3.5-flash-lite')

    def response(self, result=RESULT, finish='STOP'):
        return io.BytesIO(json.dumps({'candidates': [{'finishReason': finish,
            'content': {'parts': [{'text': json.dumps(result)}]}}]}).encode())

    def test_image_and_schema_transport(self):
        with patch('server.urllib.request.urlopen', return_value=self.response()) as call:
            self.assertEqual(RESULT, self.provider(self.task, self.task['steps'][0], 'IMAGE', ['earlier']))
        request = call.call_args.args[0]
        body = json.loads(request.data)
        self.assertIn('generativelanguage.googleapis.com', request.full_url)
        self.assertNotIn('test-secret', request.full_url)
        self.assertEqual('test-secret', request.get_header('X-goog-api-key'))
        self.assertEqual('IMAGE', body['contents'][0]['parts'][1]['inlineData']['data'])
        self.assertEqual(server.SCHEMA, body['generationConfig']['responseJsonSchema'])
        self.assertIn('earlier', body['contents'][0]['parts'][0]['text'])

    def test_tutor_has_no_image(self):
        with patch('server.urllib.request.urlopen', return_value=self.response({'answer': 'Fold lengthwise.'})) as call:
            self.assertEqual({'answer': 'Fold lengthwise.'}, self.provider.ask(self.task, self.task['steps'][0], 'How?', []))
        self.assertNotIn('inlineData', call.call_args.args[0].data.decode())

    def test_reject_truncation_and_contradiction(self):
        for response in (self.response(finish='MAX_TOKENS'), self.response({**RESULT, 'step_completed': True})):
            with patch('server.urllib.request.urlopen', return_value=response), self.assertRaises(server.ProviderError):
                self.provider(self.task, self.task['steps'][0], 'IMAGE')

    def test_429_does_not_leak_body(self):
        error = urllib.error.HTTPError('url', 429, 'secret message', {}, io.BytesIO(b'secret body'))
        with patch('server.urllib.request.urlopen', side_effect=error), self.assertRaises(server.ProviderError) as raised:
            self.provider(self.task, self.task['steps'][0], 'IMAGE')
        self.assertIn('Gemini HTTP 429', str(raised.exception))
        self.assertNotIn('secret', str(raised.exception))
