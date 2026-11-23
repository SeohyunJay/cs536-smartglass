"""List generation model names without saving or printing the API key."""
import getpass
import json
import os
import urllib.error
import urllib.parse
import urllib.request


def main():
    key = os.environ.get('GEMINI_API_KEY') or getpass.getpass('Gemini API key (hidden): ')
    token = ''
    names = set()
    try:
        while True:
            query = urllib.parse.urlencode({'pageSize': 100, 'pageToken': token})
            request = urllib.request.Request(
                'https://generativelanguage.googleapis.com/v1beta/models?' + query,
                headers={'x-goog-api-key': key})
            with urllib.request.urlopen(request, timeout=20) as response:
                data = json.load(response)
            for model in data.get('models', []):
                if 'generateContent' in model.get('supportedGenerationMethods', []):
                    names.add(model['name'].removeprefix('models/'))
            token = data.get('nextPageToken', '')
            if not token:
                break
        print('Models supporting generateContent (listing does not guarantee free quota or image support):')
        for name in sorted(names):
            print(name)
        if not names:
            print('No matching models returned.')
    except urllib.error.HTTPError as exc:
        print(f'Model listing failed: HTTP {exc.code}. No API key or response body printed.')
        return 1
    except (urllib.error.URLError, TimeoutError, ValueError):
        print('Model listing failed: network or response error.')
        return 1
    return 0


if __name__ == '__main__':
    raise SystemExit(main())
