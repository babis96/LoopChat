'use strict';
const {verifyLog}=require('./performance-log.js');
const {verifyIndexComparison}=require('./probe-index-evidence.js');
const fs=require('fs');
if(process.argv.length!==7)throw Error('usage: probe-index-log.js INSTRUMENTATION LOGCAT COMMIT BASELINE_BLOB CURRENT_BLOB');
console.log(JSON.stringify(verifyLog(verifyIndexComparison,fs.readFileSync(process.argv[2],'utf8'),fs.readFileSync(process.argv[3],'utf8'),{commit:process.argv[4],baselineBlob:process.argv[5],currentBlob:process.argv[6]})));
