const net = require('net');

// Connect to our Java TCP Socket on port 5050
const client = net.createConnection({ port: 5050 }, () => {
    console.log('Connected to J-Pay Server!');
    // Send the raw protocol string
    client.write('TRANSFER,PATIENT_101,DOCTOR_202,150.00\n');
});

client.on('data', (data) => {
    console.log('Response from Java:', data.toString());
    client.end();
});

client.on('end', () => {
    console.log('Disconnected from server.');
});