// Structure template NBT, using only strings, ints, lists and compounds.
import {mkdirSync,writeFileSync} from "node:fs";
import {dirname} from "node:path";
import {gzipSync} from "node:zlib";
const root="src/main/resources/data/lastpulse/";
function file(path,bytes){mkdirSync(dirname(root+path),{recursive:true});writeFileSync(root+path,bytes)}
const json=(name,o)=>file(name+".json",JSON.stringify(o,null,2)+"\n");
const cat=(...values)=>Buffer.concat(values), tag=n=>Buffer.from([n]);
function int(n){let b=Buffer.alloc(4);b.writeInt32BE(n);return b}
function str(s){const a=Buffer.from(s),len=Buffer.alloc(2);len.writeUInt16BE(a.length);return cat(len,a)}
const type=v=>Array.isArray(v)?9:typeof v==="number"?3:typeof v==="string"?8:10;
function encode(v){
 switch(type(v)){
 case 3:return int(v);
 case 8:return str(v);
 case 9:return cat(tag(v.length?type(v[0]):0),int(v.length),...v.map(encode));
 case 10:return cat(...Object.entries(v).map(([k,x])=>cat(tag(type(x)),str(k),encode(x))),tag(0));
 }
}
for(const [i,key] of ["aid_post","herbal_shelter"].entries()){
 const id="lastpulse:"+key, palette=[],blocks=[];
 function add(x,y,z,Name,nbt){
  if(!Name.includes(":"))Name="minecraft:"+Name;
  let state=palette.findIndex(a=>a.Name===Name);
  if(state<0){state=palette.length;palette.push({Name})}
  blocks.push({pos:[x,y,z],state,...(nbt?{nbt}:{})});
 }
 for(let x=0;x<7;x++)for(let z=0;z<5;z++){
  add(x,0,z,i?"mossy_cobblestone":"stone_bricks");
  for(let y=1;y<=4;y++){
   let edge=(x===0||x===6),end=z===0||z===4;
   if(edge&&end)add(x,y,z,i?"spruce_log":"stripped_oak_log");
   else if(y===4)add(x,y,z,i?"dark_oak_planks":(x===3||z===2)?"red_wool":"white_wool");
   else if((edge||z===4)&&y===1)add(x,y,z,i?"spruce_planks":"oak_planks");
   else if(y===1&&z===3&&x===1)add(x,y,z,"chest",{id:"minecraft:chest",LootTable:"lastpulse:chests/"+key});
   else if(y===1&&z===3&&x===5)add(x,y,z,i?"lastpulse:sterilizer":"lastpulse:medical_bench");
   else if(y===1&&z===3&&x===3)add(x,y,z,i?"composter":"lastpulse:cot");
   else if(y===1&&x===5&&z===1)add(x,y,z,"lantern");
   else add(x,y,z,"air");
  }
 }
 file("structure/"+key+".nbt",gzipSync(cat(tag(10),str(""),encode({DataVersion:3955,size:[7,5,5],palette,blocks,entities:[]}))));
 json("worldgen/template_pool/"+key,{name:id,fallback:"minecraft:empty",elements:[{weight:1,element:{element_type:"minecraft:single_pool_element",location:id,processors:"minecraft:empty",projection:"rigid"}}]});
 json("worldgen/structure/"+key,{type:"minecraft:jigsaw",biomes:i?["minecraft:forest","minecraft:birch_forest","minecraft:taiga"]:["minecraft:plains","minecraft:savanna","minecraft:meadow"],step:"surface_structures",spawn_overrides:{},terrain_adaptation:"beard_thin",start_pool:id,size:1,start_height:{absolute:-1},project_start_to_heightmap:"WORLD_SURFACE_WG",max_distance_from_center:32,use_expansion_hack:false});
 json("worldgen/structure_set/"+key,{structures:[{structure:id,weight:1}],placement:{type:"minecraft:random_spread",spacing:26,separation:12,salt:193858+i}});
 json("loot_table/chests/"+key,{type:"minecraft:chest",pools:[{rolls:1,entries:[{type:"minecraft:item",name:"lastpulse:field_guide"}]},{rolls:3,entries:(i?["extract","antiseptic","gauze","soap"]:["first_aid_kit","bandage","splint","cloth"]).map(n=>({type:"minecraft:item",name:"lastpulse:"+n}))}]});
}

