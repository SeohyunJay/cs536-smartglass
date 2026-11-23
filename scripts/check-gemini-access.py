"""One text-only request to isolate Gemini access from Android/image processing."""
import getpass
import json
import os
import re
import urllib.error
import urllib.request


def safe_message(value, key):
    text = str(value).replace(key, '[REDACTED]') if key else str(value)
    text = re.sub(r'AIza[A-Za-z0-9_-]+', '[REDACTED]', text)
    text = re.sub(r'projects/[^\s/"\']+', 'projects/[REDACTED]', text)
    return ''.join(c if c.isprintable() else ' ' for c in text)[:1500]


def main():
    key = (os.environ.get('GEMINI_API_KEY') or getpass.getpass('Gemini API key (hidden): ')).strip()
    model = os.environ.get('GEMINI_MODEL', 'gemini-3.5-flash-lite').strip()
    if not re.fullmatch(r'[a-zA-Z0-9._-]+', model):
        print('Invalid model name.'); return 1
    url = 'https://generativelanguage.googleapis.com/v1beta/models/' + model + ':generateContent'
    print('Diagnostic model:', model)
    print('Sending one text-only request: Reply with OK. No camera frame is sent.')
    body = {'contents': [{'parts': [{'text': 'Reply with OK.'}]}],
            'generationConfig': {'maxOutputTokens': 128}}
    request = urllib.request.Request(url, data=json.dumps(body).encode(), method='POST',
        headers={'x-goog-api-key': key, 'Content-Type': 'application/json'})
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            print('HTTP', response.status, '- generation endpoint is reachable.')
        return 0
    except urllib.error.HTTPError as exc:
        print('HTTP', exc.code)
        try:
            error = json.loads(exc.read(16384)).get('error', {})
            print('Google status:', safe_message(error.get('status', 'unknown'), key))
            print('Google message:', safe_message(error.get('message', 'No message'), key))
        except (ValueError, AttributeError):
            print('Non-JSON error response; body withheld.')
        return 1
    except (urllib.error.URLError, TimeoutError):
        print('Network error or timeout; check laptop connectivity.'); return 1


if __name__ == '__main__':
    raise SystemExit(main())
