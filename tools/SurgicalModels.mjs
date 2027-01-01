import {model} from "./MedicalModel.mjs";
function pouch(b,blood){
    const c=blood?"red":"blue",light=blood?"pink":"ice",dark=blood?"wine":"deep";
    b("reinforced seam","iron",3,3,6,10,10,4);
    b("hanging tab","steel",6,13,7,4,2,2);
    b("eyelet","ink",7,13.5,9,2,1,.25);
    b("foil seal","white",3,12,6,10,1,4.5);
    b("reservoir",dark,3.5,3.5,5.75,9,8,5);
    b("fluid",c,4,4,10.75,8,6,.5);
    b("meniscus",light,4,10,10.75,8,1,.5);
    b("glint","white",4.5,7,11.25,.5,3,.25);
    b("date strip","white",3,2,6,10,1,4);
    b("cap",dark,7,.5,7,2,1.5,2);
    if(blood){
        b("drop","white",7,5,11.25,3,3,.25);
        b("drop tip","white",8,8,11.25,1,1.5,.25);
    }else{
        for(let i=0;i<3;i++)b("gauge","white",8-i*.5,5+i*1.5,11.25,3+i*.5,.75,.25);
    }
}
model("blood_pack",["lastpulse:sterile_bandage","glistering_melon_slice","poppy","glass_bottle"],b=>pouch(b,true));
model("infusion",["lastpulse:gauze","water_bucket","glass_bottle","sugar"],b=>pouch(b,false));
model("surgical_kit",["lastpulse:sterile_bandage","iron_ingot","flint","lastpulse:antiseptic"],b=>{
    b("handle","ink",5,11,7,6,3,2);
    b("grip","steel",6,12,9,4,1,.25);
    b("field case","deep",1,3,5,14,9,6);
    b("lid","mint",1,10,5,14,2,6.5);
    b("belt","ink",1,8.5,5,14,1.5,6.5);
    for(const x of [2,12])b("lock","gold",x,8,11.5,2,2.5,.5);
    b("badge","white",5.5,4,11,5,4,.5);
    b("split mark","deep",6.5,5.5,11.5,3,1,.5);
    b("split mark","deep",7.5,4.5,11.5,1,3,.5);
});
model("defibrillator",["copper_ingot","iron_ingot","lastpulse:circuit","amethyst_shard"],b=>{
    b("shell","ink",2,2,5,12,11,6);
    b("fascia","orange",3,3,11,10,9,.5);
    b("screen","ink",4,6,11.5,8,5,.5);
    for(const x of [1,13]) {
        b("contact rail","steel",x,4,6,2,10,3);
        b("end cap","gold",x,13,6,2,1.5,3);
    }
    b("charge","gold",8,9,12,2,1.5,.25);
    b("charge","gold",6,8,12,4,1,.25);
    b("charge","gold",6,6.5,12,2,1.5,.25);
    b("switch","white",5,4,11.5,6,1,.5);
});
model("circulation_support",["lastpulse:infusion","lastpulse:circuit","copper_ingot","quartz"],b=>{
    b("frame","iron",3,2,5,10,12,6);
    b("chamber","wine",4,4,11,8,8,1);
    b("core","red",5,5,12,6,6,.5);
    for(const x of [1,13]) {
        b("pressure tank","white",x,3,6,2,10,4);
        b("collar","red",x,10,6,2,2,4.5);
    }
    for(const x of [4,10])b("line","white",x,7.5,12.5,2,1,.5);
    b("line","white",6,7.5,12.5,1.5,3,.5);
    b("line","white",7.5,6,12.5,1.5,2,.5);
    b("line","white",9,6,12.5,1,2.5,.5);
    b("port","ink",6,13,6,4,2,4);
});
function device(b,advanced){
    const trim=advanced?"mint":"orange",metal=advanced?"white":"steel",base=advanced?"plum":"iron";
    b("joint",base,5,10,5,6,5,6);
    b("socket","ink",4,11,4.5,8,2,7);
    b("hinge",trim,6,10.5,11.5,4,3,.5);
    b("bearing",base,7,11,12,2,2,.5);
    for(const x of [5,9])b("strut",metal,x,4,6,2,6,4);
    b("core",advanced?"violet":"rust",7,4,7,2,6,2);
    if(advanced){
        b("feedback",trim,7.5,4,9,1,6,1);
        for(const x of [4,10])b("shield",metal,x,6,5,2,3,6);
    }else{
        b("brace","rust",4.5,6,5.5,7,1.5,5);
        b("clasp","gold",7,6,10.5,2,1.5,.5);
    }
    b("foot plate",base,4,2,5,8,2,7);
    for(const x of [4,7,10])b("pad",trim,x,1,5,2,1,7);
}
model("mechanical_prosthesis",["lastpulse:splint","iron_ingot","copper_ingot","iron_ingot"],b=>device(b,false));
model("advanced_prosthesis",["lastpulse:mechanical_prosthesis","diamond","amethyst_shard","lastpulse:circuit"],b=>device(b,true));

