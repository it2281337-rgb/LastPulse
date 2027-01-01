import {model} from "./MedicalModel.mjs";
import {mkdirSync,writeFileSync} from "node:fs";
import {dirname} from "node:path";
const data="src/main/resources/data/lastpulse/", art="src/main/resources/assets/lastpulse/";
function save(path,obj){mkdirSync(dirname(path),{recursive:true});writeFileSync(path,JSON.stringify(obj,null,2)+"\n")}
const recipes={
 medical_bench:["crafting_table","iron_ingot","lastpulse:bandage"],
 cot:["white_bed","lastpulse:cloth","stick"],
 cabinet:["barrel","iron_ingot","paper"],
 sterilizer:["furnace","copper_ingot","glass"],
 laboratory:["brewing_stand","copper_ingot","glass","lastpulse:extract"],
 scanner:["spyglass","redstone","gold_ingot"],
 monitor:["lastpulse:circuit","glass","iron_ingot"],
 first_aid_kit:["leather","string","lastpulse:cloth"],
 medical_bag:["leather","leather","string","iron_ingot","lastpulse:cloth"],
 field_guide:["paper","paper","lastpulse:cloth"],
 extract:["brown_mushroom","dandelion","glass_bottle"],circuit:null
};
function cross(b,x,y,z){b("cross","red",x,y+1,z,3,1,.3);b("stem","red",x+1,y,z,1,3,.3)}
for(const [id,recipe] of Object.entries(recipes)){
 const block=Object.keys(recipes).indexOf(id)<7;
 model(id,recipe,b=>{
 if(!block){
  if(id==="extract"){
    b("vial","ice",5,2,6,6,8,4);b("extract","mint",5,3,5.75,6,4,.3);
    b("neck","steel",6,10,7,4,2,2);b("cap","gold",5,12,6,6,2,4);return;
  }
  if(id==="circuit"){
    b("board","deep",3,3,7,10,10,1);b("controller","ink",6,6,6,4,4,1);
    for(let i=4;i<13;i+=2)b("trace","gold",i,3,6.6,1,10,.4);return;
  }
  if(id==="field_guide"){
    b("pages","white",4,2,6,9,12,3);b("cover","deep",3,2,5,10,12,1);
    b("spine","iron",3,2,5,1,12,4);cross(b,7,8,4.7);b("title","mint",5,5,4.7,6,1,.3);return;
  }
  b("case",id==="medical_bag"?"deep":"white",2,3,4,12,9,8);
  b("zipper","iron",2,9,3.8,12,1,.3);
  if(id==="medical_bag"){
    for(const x of [5,10]) b("anchor","iron",x,12,7,1,1,2);
    b("grip","steel",5,13,7,6,1,2);
    for(const x of [2.5,12.5]) b("webbing","ink",x,3,3.6,1,6,.4);
    b("pull","gold",11,8.5,3.4,1,1.5,.4);
  } else b("handle","steel",5,12,7,6,2,2);
  b("pocket","steel",4,4,3,8,5,1);cross(b,6.5,5,2.7);return;
 }
 if(id==="cot"||id==="medical_bench"){
   const h=id==="cot"?8:16;
   for(const x of [1,13])for(const z of [1,13])b("leg","iron",x,0,z,2,h-3,2);
   b("frame","deep",0,h-4,0,16,2,16);b("top","white",0,h-2,0,16,2,16);
   if(h===8)b("cushion","mint",1,8,11,14,.5,4);
   else {b("drawer","steel",2,6,2,12,6,12);cross(b,6.5,7,1.7)}
   return;
 }
 b("frame","iron",0,0,0,16,16,16);
 b("front","white",1,1,-.2,14,14,.3);
 if(id==="cabinet"){
   for(const x of [2,8])b("door","deep",x,2,-.4,5.8,12,.3);
   cross(b,3,8,-.7);b("latch","steel",9,6,-.6,1,4,.3);return;
 }
 b("display","ink",2,6,-.4,12,8,.3);
 const color={sterilizer:"orange",laboratory:"violet",monitor:"mint",scanner:"ice"}[id];
 for(let i=0;i<5;i++){
   const h=id==="monitor"?[2,3,6,1,3][i]:id==="scanner"?5:i+1;
   b("signal",color,3+i*2,7,-.6,1,h,.3);
 }
 b("switch",color,10,3,-.5,3,1,.3);b("slot","ink",3,3,-.5,5,1,.3);
 },true);
 if(!block)continue;
 const variants={};
 for(const [facing,y] of Object.entries({north:0,east:90,south:180,west:270,up:0,down:0}))
    if(id==="cabinet" || (facing!=="up" && facing!=="down")) variants["facing="+facing]={model:"lastpulse:item/"+id,y};
 save(art+"blockstates/"+id+".json",{variants});
 save(data+"loot_table/blocks/"+id+".json",{type:"minecraft:block",pools:[{rolls:1,entries:[{type:"minecraft:item",name:"lastpulse:"+id}],conditions:[{condition:"minecraft:survives_explosion"}]}]});
}
const stages=["cloth","field_guide","medical_bench","first_aid_kit","laboratory","circuit","advanced_prosthesis"];
for(const [i,id] of stages.entries()){
 let display={icon:{id:"lastpulse:"+id},title:{translate:"lastpulse.goal."+id},description:{translate:"lastpulse.goal."+id+".hint"},frame:i===6?"challenge":"task",show_toast:true,announce_to_chat:false,hidden:false};
 if(!i)display.background="minecraft:textures/block/dark_oak_planks.png";
 save(data+"advancement/care/"+id+".json",{parent:i?"lastpulse:care/"+stages[i-1]:undefined,display,
 criteria:{obtain:{trigger:"minecraft:inventory_changed",conditions:{items:[{items:"lastpulse:"+id}]}}}});
}

