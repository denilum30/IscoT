package iscot.servidor;

import java.net.Socket;
import java.util.List;
import java.io.EOFException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import iscot.events.Event;
import iscot.events.RegistrationEvent;
//D109
public class DealWithCliente extends Thread{

    private Socket cliente;
    private int ID;
    private final List<DealWithCliente> clientes;
    private static int proximoID = 1;
    private ObjectOutputStream saida;
    
    public DealWithCliente(Socket cliente, List<DealWithCliente> clientes){
        this.cliente = cliente;
        this.clientes = clientes;
    }

    public void run(){
        
        try{ //vao se receber dados do tipo objeto

            saida = new ObjectOutputStream(cliente.getOutputStream());//abrir o canal de escrita deste socket
            saida.flush();                                            //canal que pode ser usado para enviar vários objetos
            
            ObjectInputStream ligacao = new ObjectInputStream(cliente.getInputStream()); //vai buscar a ligação onde se vai receber
            
            while(true){ //ciclo permite receber varias mensagens/eventos do 
                Object recebido = ligacao.readObject(); //o read.object espera por um objeto do cliente
                                                        //fica tipo object pq antes de verificarmos n sabemos que tipo é
                if( recebido instanceof RegistrationEvent){
                    RegistrationEvent registo = (RegistrationEvent) recebido; //cast permite guardar nesse tipo e ter acesso ao que a classe oferece
                    
                    atribuirID();

                    synchronized (clientes) { //adicionar o cliente à lista de clientes
                        clientes.add(this);  
                    }
                    System.out.println("Registo recebido" + registo);
                }else if(recebido instanceof Event){
                    Event evento = (Event) recebido; //se eu fizesse aqui enviarEvento ia mandar para este mesmo socket
                    System.out.println("Evento recebido" + evento);
                }else{
                    System.out.println("O objeto enviado não é um evento");
                }

                }
            }catch(EOFException e){
                System.out.println("ligação fechada");
            }catch (IOException e ){
                System.err.println("erro na ligação");
            }catch(ClassNotFoundException e){
                System.err.println("a classe recebida não foi reconhecida");
            }
            finally { //finnaly executa quando a thread termina mm que tenha havido erro
                try {
                    cliente.close(); //fecha se a ligação deste cliente
                }catch(IOException e){
                    System.err.println("erro ao fechar ligação" + e.getMessage());
                }
            }
        }

        public synchronized void atribuirID(){
            this.ID = gerarProximoID();
        }

        private int gerarProximoID() {
            return proximoID++;
        }

        public synchronized void enviarEvento(Event evento) throws IOException{ //metodo que nos permite escreevr no canal de saida qd preciso
            saida.writeObject(evento);
            saida.flush();
        }
    } 

