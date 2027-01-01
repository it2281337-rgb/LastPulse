// Run node tools/SurgicalModels.mjs from the repository root (Node 22.15+).
// Cuboids are in Minecraft model units. All textures are made from scratch.
import {mkdirSync,writeFileSync} from "node:fs";
import {crc32,deflateSync} from "node:zlib";
import {createHash} from "node:crypto";

const art="src/main/resources/assets/lastpulse", data="src/main/resources/data/lastpulse";
const save=(path,json,indent=2)=>writeFileSync(path,JSON.stringify(json,null,indent)+"\n");
mkdirSync("tools/blockbench",{recursive:true});
const palette = {
    ink:"192632", iron:"517182", steel:"97b7be", white:"e9f4e7",
    mint:"59e3c9", deep:"18626a", orange:"f58b47", gold:"ffdc76",
    rust:"985537", wine:"932646", pink:"ff7b78", red:"de4353",
    blue:"378dcc", ice:"85e7fc", violet:"827dde", plum:"40365b"
};
function png(colors){
    function int(n){const b=Buffer.alloc(4);b.writeUInt32BE(n);return b}
    function chunk(tag,body){
        const bytes=Buffer.concat([Buffer.from(tag),body]);
        return Buffer.concat([int(body.length),bytes,int(crc32(bytes))]);
    }
    const pixels=[];
    for(let y=0;y<16;y++){
        pixels.push(0);
        for(let x=0;x<16;x++){
            const light=(y%4===0 ? 13 : y%4===3 ? -18 : 0)+(x%4===0 ? 9 : x%4===3 ? -9 : 0);
            for(const byte of Buffer.from(palette[colors[(y>>2)*4+(x>>2)] ?? "ink"],"hex"))
                pixels.push(Math.max(0,Math.min(255,byte+light)));
        }
    }
    return Buffer.concat([Buffer.from("89504e470d0a1a0a","hex"),
        chunk("IHDR",Buffer.concat([int(16),int(16),Buffer.from([8,2,0,0,0])])),
        chunk("IDAT",deflateSync(Buffer.from(pixels))),chunk("IEND",Buffer.alloc(0))]);
}
const names=["north","east","south","west","up","down"];
const standardDisplay = {
    gui:{rotation:[18,-24,-8],scale:[.91,.91,.91]},
    ground:{translation:[0,3,0],scale:[.48,.48,.48]},
    fixed:{rotation:[0,180,0],scale:[.9,.9,.9]},
    thirdperson_righthand:{rotation:[0,0,0],translation:[0,3,1],scale:[.6,.6,.6]},
    firstperson_righthand:{rotation:[0,-35,0],translation:[2,2,0],scale:[.64,.64,.64]}
};
export function model(id,ingredients,build,front=false){
    const display=front?{...standardDisplay,gui:{rotation:[18,156,0],scale:[.85,.85,.85]}}:standardDisplay;
    const colors=[],elements=[];
    function box(name,color,x,y,z,w,h,d){
        if(!palette[color] || Math.min(w,h,d)<=0)throw Error(name);
        if(!colors.includes(color))colors.push(color);
        const i=colors.indexOf(color),u=(i%4)*4,v=(i>>2)*4;
        const faces=Object.fromEntries(names.map(side=>[side,{uv:[u,v,u+4,v+4],texture:"#0"}]));
        elements.push({name,from:[x,y,z],to:[x+w,y+h,z+d],faces});
    }
    build(box);
    const bytes=png(colors);
    writeFileSync(art+"/textures/item/"+id+".png",bytes);
    save(art+"/models/item/"+id+".json",{textures:{0:"lastpulse:item/"+id,particle:"#0"},display,elements},0);
    const parts=elements.map((e,i)=>{
        const uuid=createHash("sha256").update(id+"/"+i).digest("hex").slice(0,32)
            .replace(/(.{8})(.{4})(.{4})(.{4})(.{12})/,"$1-$2-$3-$4-$5");
        const faces=Object.fromEntries(names.map(side=>[side,{uv:e.faces[side].uv,texture:0}]));
        return {...e,faces,type:"cube",origin:[8,8,8],uuid,box_uv:false};
    });
    save("tools/blockbench/"+id+".bbmodel",{
        meta:{format_version:"4.10",model_format:"java_block",box_uv:false},
        name:id,resolution:{width:16,height:16},elements:parts,outliner:parts.map(p=>p.uuid),display,
        textures:[{id:"0",name:id+".png",namespace:"lastpulse",folder:"item",width:16,height:16,
            uv_width:16,uv_height:16,source:"data:image/png;base64,"+bytes.toString("base64")}]
    },0);
    if (!ingredients) return;
    const item="lastpulse:"+id;
    const inputs=ingredients.map(name=>({item:name.includes(":")?name:"minecraft:"+name}));
    save(data+"/recipe/"+id+".json",{type:"minecraft:crafting_shapeless",category:"misc",
        ingredients:inputs,result:{id:item,count:1}});
    save(data+"/advancement/recipes/misc/"+id+".json",{
        parent:"minecraft:recipes/root",criteria:{
            has_ingredient:{trigger:"minecraft:inventory_changed",conditions:{items:[{items:inputs[0].item}]}},
            has_the_recipe:{trigger:"minecraft:recipe_unlocked",conditions:{recipe:item}}
        },requirements:[["has_ingredient","has_the_recipe"]],rewards:{recipes:[item]}
    });
}


