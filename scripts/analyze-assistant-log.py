"""Summarize exported JSONL without inventing visual ground truth or capture latency."""
import argparse
import json
import statistics
from pathlib import Path

def summary(events):
    frames=[e for e in events if e.get("event")=="frame_received"]
    checks=[e for e in events if e.get("event")=="check_accepted"]
    responses=[e for e in events if e.get("event")=="ai_response" and e.get("accepted") and e.get("mode")=="cloud"]
    labels={e.get("request_id"):e["ground_truth_completed"] for e in events
            if e.get("event")=="human_label" and type(e.get("ground_truth_completed")) is bool}
    judged=[e for e in responses if e.get("request_id") in labels and e.get("result")]
    truth_positive=[e for e in judged if labels[e["request_id"]]]
    advanced=[e for e in judged if e.get("advanced")]
    times=[e["received_elapsed_ms"] for e in frames]
    duration=(max(times)-min(times))/1000 if len(times)>1 else 0
    gaps=[e["interarrival_ms"] for e in frames if e.get("interarrival_ms",0)>0]
    latencies=[e["ai_request_latency_ms"] for e in responses if "ai_request_latency_ms" in e]
    ui=[e["check_to_instruction_ms"] for e in events if e.get("event")=="instruction_displayed" and "check_to_instruction_ms" in e]
    return {
        "received_http_frames":len(frames),"frame_receive_span_seconds":duration,
        "jpeg_payload_bytes":sum(e.get("jpeg_bytes",0) for e in frames),
        "frame_arrival_interval_stddev_ms":statistics.pstdev(gaps) if gaps else None,
        "gaps_over_1000ms":sum(e.get("stall_over_1000ms",False) for e in frames),
        "stream_failures":sum(e.get("event")=="stream_failure" for e in events),
        "cloud_check_count":sum(e.get("mode")=="cloud" for e in checks),
        "mock_check_count":sum(e.get("mode")=="mock" for e in checks),
        "check_count_per_receive_second":len(checks)/duration if duration else None,
        "accepted_cloud_response_count":len(responses),
        "mean_ai_request_ms_including_preprocessing_and_transport":statistics.mean(latencies) if latencies else None,
        "mean_check_to_ui_update_ms_all_modes":statistics.mean(ui) if ui else None,
        "labeled_cloud_checks":len(judged),
        "binary_completion_accuracy":sum((e["result"]=="completed")==labels[e["request_id"]] for e in judged)/len(judged) if judged else None,
        "incorrect_advancement_fraction_of_labeled_advances":sum(not labels[e["request_id"]] for e in advanced)/len(advanced) if advanced else None,
        "missed_recognition_fraction_of_labeled_completed_states":sum(e["result"]!="completed" for e in truth_positive)/len(truth_positive) if truth_positive else None,
        "camera_to_glasses_display_latency_ms":None,
        "notes":"No synchronized capture timestamp. Unlabeled accuracy is null. Uncertain/error must not be assumed correct. Interarrival variability is not network-only jitter."
    }

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument("log",type=Path);args=parser.parse_args()
    events=[json.loads(line) for line in args.log.read_text(encoding="utf-8-sig").splitlines() if line.strip()]
    print(json.dumps(summary(events),indent=2))
