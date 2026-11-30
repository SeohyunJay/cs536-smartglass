"""Analyze a recorded baseline; never equate session spans with active trial time.
Usage: python Bonus-PartC/analyze_baseline.py --logs data/baseline-logs --out RESULTS
Requires matplotlib. Raw logs are read-only; generated outputs contain no images or keys.
"""
import argparse, collections, csv, hashlib, json, pathlib, statistics
import matplotlib
matplotlib.use('Agg')
import matplotlib.pyplot as plt

BASELINE='7c78f702-7fd0-4f4f-afa4-30b3189dec66.jsonl'
def percentile(values, q):
    v=sorted(values)
    if not v: return None
    pos=(len(v)-1)*q; lo=int(pos); hi=min(lo+1,len(v)-1)
    return v[lo]+(v[hi]-v[lo])*(pos-lo)
def stats(v):
    return {'n':len(v),'mean':statistics.mean(v) if v else None,
            'median':statistics.median(v) if v else None,'p95':percentile(v,.95),
            'min':min(v) if v else None,'max':max(v) if v else None}
def read(p):
    return [json.loads(s) for s in p.read_text(encoding='utf-8-sig').splitlines() if s.strip()]
def save_csv(path, rows):
    if not rows:return
    with path.open('w',newline='',encoding='utf-8') as f:
        w=csv.DictWriter(f,fieldnames=list(rows[0]));w.writeheader();w.writerows(rows)
def main():
    ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--logs',type=pathlib.Path,required=True);ap.add_argument('--out',type=pathlib.Path,required=True);a=ap.parse_args();a.out.mkdir(parents=True,exist_ok=True)
    sessions=[]
    for p in sorted(a.logs.glob('*.jsonl')):
        es=read(p); counts=collections.Counter(e['event'] for e in es)
        frames=[e for e in es if e['event']=='frame_received']
        sessions.append({'file':p.name,'sha256':hashlib.sha256(p.read_bytes()).hexdigest(),
          'events':len(es),'http_frame_responses':len(frames),'task_completions':counts['task_completed'],
          'automatic_checks':sum(e['event']=='check_accepted' and bool(e.get('automatic')) for e in es),
          'cloud_response_errors':sum(e['event']=='ai_response' and e.get('mode')=='cloud' and bool(e.get('error')) for e in es),
          'mock_responses':sum(e['event']=='ai_response' and e.get('mode')=='mock' for e in es),
          'human_labels':counts['human_label'], 'stream_failures':counts['stream_failure']})
    save_csv(a.out/'session-inventory.csv',sessions)
    es=read(a.logs/BASELINE)
    end=next(i for i,e in enumerate(es) if e['event']=='task_completed')
    begin=max(i for i,e in enumerate(es[:end]) if e['event']=='start')
    run=es[begin:end+1];t0=run[0]['elapsed_ms'];duration=(run[-1]['elapsed_ms']-t0)/1000
    frames=[e for e in run if e['event']=='frame_received']; ai=[e for e in run if e['event']=='ai_response']; checks=[e for e in run if e['event']=='check_accepted']
    assert len(checks)==len(ai) and all(e.get('automatic') and e.get('mode')=='cloud' for e in checks)
    assert not any(e['event'] in ('reset','previous','manual_confirm') for e in run)
    ids={e['request_id'] for e in checks};assert {e['request_id'] for e in ai}==ids
    unique=[e for i,e in enumerate(frames) if i==0 or e['frame_id']!=frames[i-1]['frame_id']]
    duplicates=[e for i,e in enumerate(frames) if i and e['frame_id']==frames[i-1]['frame_id']]
    gaps=[b['received_elapsed_ms']-a['received_elapsed_ms'] for a,b in zip(frames,frames[1:])]
    lat=[e['ai_request_latency_ms'] for e in ai]
    outcomes=collections.Counter(e.get('result','error') for e in ai)
    delivered=[e for e in run if e['event']=='glasses_delivery' and e.get('outcome')=='sent']
    ack=[e['ack_elapsed_ms']-e['queued_elapsed_ms'] for e in delivered]
    transport=[e for e in run if e['event']=='ai_transport']
    rows=[{'check_number':i+1,'seconds_since_start':(e['elapsed_ms']-t0)/1000,'step':e['checked_step_id'],'result':e.get('result'),'advanced':e.get('advanced'),'request_ms':e['ai_request_latency_ms']} for i,e in enumerate(ai)]
    save_csv(a.out/'automatic-run-checks.csv',rows)
    steps=[];prev=t0
    for e in run:
        if e['event']=='step_recognized':
            steps.append({'step':e['checked_step_id'],'completion_s':(e['elapsed_ms']-t0)/1000,'step_elapsed_s':(e['elapsed_ms']-prev)/1000});prev=e['elapsed_ms']
    assert len(steps)==5
    save_csv(a.out/'automatic-run-steps.csv',steps)
    metrics={'scope':'Single selected successful automatic run; not all debugging sessions',
      'source_file':BASELINE,'start_elapsed_ms':t0,'end_elapsed_ms':run[-1]['elapsed_ms'],
      'duration_s':duration,'automatic_checks':len(checks),'interval_ms':sorted(set(e['interval_ms'] for e in checks)),
      'outcomes':dict(outcomes),'ai_request_duration_ms':stats(lat),'received_http_frames':len(frames),
      'observed_distinct_frame_ids':len(unique),'adjacent_duplicate_responses':len(duplicates),
      'jpeg_payload_bytes':sum(e['jpeg_bytes'] for e in frames),
      'duplicate_jpeg_payload_bytes':sum(e['jpeg_bytes'] for e in duplicates),
      'jpeg_payload_mbps_over_task_window':sum(e['jpeg_bytes'] for e in frames)*8/duration/1e6,
      'distinct_frame_arrival_rate_over_task_window':len(unique)/duration,
      'interarrival_ms':stats(gaps),'interarrival_stddev_ms':statistics.pstdev(gaps),
      'gaps_above_1000ms':sum(g>1000 for g in gaps),
      'stream_failures':sum(e['event']=='stream_failure' for e in run),
      'ai_response_errors':sum(bool(e.get('error')) for e in ai),
      'glasses_delivery_acknowledgements':len(delivered),'glasses_queue_to_ack_ms':stats(ack),
      'ai_request_json_bytes':sum(e.get('request_json_bytes',0) for e in transport),
      'ai_response_json_bytes':sum(e.get('response_json_bytes',0) for e in transport),
      'human_labels':sum(e['event']=='human_label' for e in run),
      'recognition_accuracy':None,'camera_to_display_latency_ms':None,
      'limitations':['No independent correctness labels; model statuses are not ground truth.',
      'Queue-to-ack is delivery timing, not optical display timing.',
      'JPEG payload Mbps excludes protocol overhead; not total bidirectional network throughput.',
      'Frame-arrival variability includes application scheduling; not network-only jitter.',
      'Selected success is not an unbiased success-rate sample.',
      'Home setup reported by user for latest tests; historical network metadata unrecorded.',
      'No documented repeated PAL3.0/5G scenario coverage.']}
    (a.out/'automatic-run-metrics.json').write_text(json.dumps(metrics,indent=2))
    plt.rcParams.update({'font.size':10,'axes.spines.top':False,'axes.spines.right':False})
    fig,axs=plt.subplots(2,2,figsize=(11,7.5),layout='constrained')
    colors={'completed':'#187b67','uncertain':'#bf8c20','incomplete':'#4677ab','possible_error':'#bd5147'}
    ax=axs[0,0]
    for status in colors:
        subset=[r for r in rows if r['result']==status]
        ax.scatter([r['seconds_since_start'] for r in subset],[r['request_ms']/1000 for r in subset],color=colors[status],label=status,s=32)
    ax.set(xlabel='Seconds since task start',ylabel='AI request duration (s)',title='22 automatic checks');ax.legend(fontsize=8, loc='upper right', framealpha=0.95)
    ax=axs[0,1];ax.bar(list(outcomes),list(outcomes.values()),color=[colors.get(k,'gray') for k in outcomes]);ax.set(title='Model assessments (not accuracy)',ylabel='Count');ax.tick_params(axis='x',rotation=15)
    ax=axs[1,0];ax.bar(range(1,6),[s['step_elapsed_s'] for s in steps],color='#4677ab');ax.set(xticks=range(1,6),xlabel='Step number',ylabel='Elapsed time (s)',title='Step time includes folding, waiting and checks')
    ax=axs[1,1];ax.hist(gaps,bins=30,color='#187b67');ax.set(xlabel='HTTP frame interarrival time (ms)',ylabel='Count',title='HTTP frame-arrival intervals')
    fig.suptitle('Home-network baseline: one completed automatic airplane run',fontsize=14)
    fig.savefig(a.out/'automatic-run-performance.png',dpi=180);fig.savefig(a.out/'automatic-run-performance.pdf');plt.close(fig)
    print(json.dumps(metrics,indent=2))
if __name__=='__main__':main()
