import {useEffect, useState} from "react";
import {Bell} from "lucide-react";
import ReminderCard from "./ReminderCard.jsx";
import {apiFetch,API_BASE} from "../api/http.js";

export default function CycleWelcome({user,summary,onToast,onSettings}) {
  const key="femora-setup-"+user.userId;
  const [stage,setStage]=useState(()=>{
    try {return localStorage.getItem(key) || "prompt";} catch {return "prompt";}
  });
  const [status,setStatus]=useState("");
  useEffect(()=>{
    let live=true;
    const refresh=()=>apiFetch(API_BASE+"/api/reminders").then(r=>r.ok?r.json():null)
      .then(data=>{if(live && data) setStatus(data.status);}).catch(()=>{});
    refresh();
    const timer=setInterval(refresh,60000);
    return ()=>{live=false;clearInterval(timer);};
  },[summary]);
  function go(next) {
    setStage(next);
    try {localStorage.setItem(key,next);} catch { /* This session only. */ }
  }
  const setup=stage==="setup";
  const waiting=status==="Date alerts waiting for more cycles";
  const prompt=stage==="welcome" || (stage==="prompt" && status==="Off");
  return <section className="cy cy-welcome" aria-label="Email reminders">
    <div className="cy-row">
      <Bell size={17} aria-hidden="true"/><strong>Email reminders</strong>
      {!setup && !prompt && <span>{waiting ? "Preliminary estimate · No date alert scheduled" : status}</span>}
      <div className="cy-tools">
        {prompt && <button type="button" onClick={()=>go("setup")} aria-expanded="false">Set up reminders</button>}
        {prompt && <button type="button" onClick={()=>go("done")}>Maybe later</button>}
        {setup && <button type="button" onClick={()=>go("done")}>Close</button>}
        {!setup && !prompt && <button type="button" onClick={waiting ? ()=>go("setup") : onSettings}>{waiting ? "Review estimate options" : "Manage in Settings"}</button>}
      </div>
    </div>
    {setup && <ReminderCard user={user} onToast={onToast} onSaved={data=>{setStatus(data.status);go("done");}}/>}
  </section>;
}
