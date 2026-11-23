import importlib.util
from pathlib import Path
import unittest
spec=importlib.util.spec_from_file_location("metrics",Path(__file__).resolve().parents[1]/"scripts/analyze-assistant-log.py")
metrics=importlib.util.module_from_spec(spec);spec.loader.exec_module(metrics)
class MetricsTest(unittest.TestCase):
    def test_no_labels_means_no_accuracy(self):
        self.assertIsNone(metrics.summary([])["binary_completion_accuracy"])
    def test_manual_and_mock_never_count_as_ai_accuracy(self):
        events=[{"event":"ai_response","request_id":"a","accepted":True,"mode":"cloud","result":"completed","advanced":True},
                {"event":"ai_response","request_id":"b","accepted":True,"mode":"mock","result":"completed","advanced":True},
                {"event":"human_label","request_id":"a","ground_truth_completed":False},
                {"event":"human_label","request_id":"b","ground_truth_completed":True}]
        result=metrics.summary(events)
        self.assertEqual(1,result["labeled_cloud_checks"]);self.assertEqual(0,result["binary_completion_accuracy"])
        self.assertEqual(1,result["incorrect_advancement_fraction_of_labeled_advances"])
