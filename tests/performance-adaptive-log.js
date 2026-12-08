'use strict';
const {verifyLog}=require('./performance-log.js');
const {verifyAdaptive}=require('./performance-adaptive-evidence.js');
const fs=require('fs');
if(process.argv.length!==7)throw Error('usage: performance-adaptive-log.js INSTRUMENTATION LOGCAT COMMIT BASELINE_BLOB CURRENT_BLOB');
console.log(JSON.stringify(verifyLog(verifyAdaptive,fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),{commit:process.argv[4],baselineBlob:process.argv[5],currentBlob:process.argv[6]})));
