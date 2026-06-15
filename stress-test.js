const net = require('net');

const TOTAL_REQUESTS = 100;
let completed = 0;

console.log(`🚀 Starting Stress Test: Firing ${TOTAL_REQUESTS} concurrent transfers of ₹1.00...`);

for (let i = 0; i < TOTAL_REQUESTS; i++) {
    // We open 100 TCP Sockets simultaneously
    const client = net.createConnection({ port: 5050 }, () => {
        client.write('TRANSFER,PATIENT_101,DOCTOR_202,1.00\n');
    });

    client.on('data', (data) => {
        completed++;
        process.stdout.write('.'); // Print a dot for every successful transaction
        
        if (completed === TOTAL_REQUESTS) {
            console.log('\n✅ All 100 requests processed by J-Pay Engine!');
            process.exit(0);
        }
        client.end();
    });

    client.on('error', (err) => {
        console.error('\n❌ Socket error (Server crashed or dropped connection):', err.message);
    });
}